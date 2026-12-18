package io.legado.app.model.jsSource

import androidx.collection.LruCache
import com.script.CompiledScript
import com.script.ScriptBindings
import com.script.buildScriptBindings
import com.script.rhino.RhinoScriptEngine
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.CacheManager
import io.legado.app.help.JsExtensions
import io.legado.app.help.http.CookieStore
import io.legado.app.help.source.getShareScope
import io.legado.app.utils.GSON
import org.mozilla.javascript.Function as JsFunction
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import org.mozilla.javascript.Wrapper
import kotlin.coroutines.CoroutineContext

/**
 * JS 单文件书源执行器。
 * 每次调用新建 scope（并发隔离）：绑定 → 挂共享原型（jsLib）→ eval 主脚本 → eval 调用表达式。
 * args 以绑定进 scope，既是函数参数也是环境绑定。
 */
class JsSourceEngine(
    private val source: BookSource,
    private val coroutineContext: CoroutineContext? = null,
) : JsExtensions {

    override fun getSource(): BaseSource = source

    override fun getTag(): String = source.bookSourceUrl

    /** 调用顶层函数并归一化返回值；函数缺失抛出明确错误 */
    fun callFunction(name: String, args: List<Pair<String, Any?>>): String? {
        val scope = buildScope(args)
        if (ScriptableObject.getProperty(scope, name) !is JsFunction) {
            throw NoStackTraceException("JS源缺少函数 $name")
        }
        val callExpr = "$name(${args.joinToString(", ") { it.first }})"
        val raw = compile(callExpr).eval(scope, coroutineContext)
        return normalizeJsResult(raw, coroutineContext)
    }

    /** 调用可选顶层函数：缺失返回 null */
    fun callFunctionIfExists(name: String, args: List<Pair<String, Any?>>): String? {
        val scope = buildScope(args)
        if (ScriptableObject.getProperty(scope, name) !is JsFunction) {
            return null
        }
        val callExpr = "$name(${args.joinToString(", ") { it.first }})"
        val raw = compile(callExpr).eval(scope, coroutineContext)
        return normalizeJsResult(raw, coroutineContext)
    }

    private fun buildScope(args: List<Pair<String, Any?>>): Scriptable {
        val mainJs = source.mainJs
        if (mainJs.isNullOrBlank()) throw NoStackTraceException("mainJs 为空，不是JS源")
        val bindings = buildScriptBindings { b ->
            b["java"] = this
            b["source"] = source
            b["baseUrl"] = source.getKey()
            b["cookie"] = CookieStore
            b["cache"] = CacheManager
            args.forEach { (k, v) -> b[k] = v }
        }
        val shared = source.getShareScope(coroutineContext)
        val scope = if (shared == null) {
            RhinoScriptEngine.getRuntimeScope(bindings)
        } else {
            bindings.apply { prototype = shared }
        }
        compile(mainJs).eval(scope, coroutineContext)
        return scope
    }

    companion object {

        /**
         * 主脚本与调用表达式共用的编译缓存。挂在 companion 上被所有实例/线程全局共享，
         * 用 androidx LruCache（内部自带同步），64 格避免多源并发反复重编译。
         */
        private val scriptCache = LruCache<String, CompiledScript>(64)

        private fun compile(js: String): CompiledScript {
            scriptCache[js]?.let { return it }
            return RhinoScriptEngine.compile(js).also { scriptCache.put(js, it) }
        }

        /**
         * JS 返回值归一化：String 原样；null/Undefined→null；
         * NativeObject/NativeArray 等 Scriptable 走 JS 引擎自身 JSON.stringify；
         * 其余包装对象走 GSON。
         */
        fun normalizeJsResult(result: Any?, coroutineContext: CoroutineContext? = null): String? {
            var value = result
            if (value is Wrapper) value = value.unwrap()
            return when {
                value == null || value is Undefined -> null
                value is String -> value
                value is CharSequence -> value.toString()
                value is Scriptable -> try {
                    RhinoScriptEngine.stringifyScriptable(
                        value,
                        coroutineContext,
                        throwOnFailure = true,
                    ) ?: GSON.toJson(value)
                } catch (e: Exception) {
                    throw NoStackTraceException("JS返回值 JSON.stringify 失败: ${e.message}")
                }

                else -> GSON.toJson(value)
            }
        }
    }
}
