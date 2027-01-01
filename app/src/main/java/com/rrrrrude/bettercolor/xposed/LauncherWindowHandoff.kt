package com.rrrrrude.bettercolor.xposed

import android.graphics.RectF
import android.util.Log
import com.rrrrrude.bettercolor.data.LauncherAnimationScene
import com.rrrrrude.bettercolor.data.LauncherWindowTransition
import io.github.libxposed.api.XposedInterface.HookHandle

internal class LauncherWindowHandoff(
    private val module: BetterColorModule,
    private val enabled: () -> Boolean,
) {
    @Volatile private var failed = false

    fun install(loader: ClassLoader) {
        val installed = mutableListOf<HookHandle>()
        runCatching {
            val helper = loader.loadClass("com.android.quickstep.util.animation.RectTransformHelper")
            val params = loader.loadClass("com.android.quickstep.util.animation.RectTransformHelper\$TransformParams")
            val updater = loader.loadClass("com.android.quickstep.util.animation.IconLayerUpdater")
            val type = helper.getDeclaredField("mAnimType").apply { isAccessible = true }
            val client = params.getDeclaredMethod("getIsClientAnim")
            val calculateAlpha = helper.getDeclaredMethod(
                "calculateWindowAlpha", params, RectF::class.java, RectF::class.java, Boolean::class.javaPrimitiveType,
            )
            installed += module.hook(calculateAlpha).setId("launcher-window-handoff").intercept { chain ->
                val original = chain.proceed()
                if (!enabled() || failed) return@intercept original
                runCatching {
                    val name = (type.get(chain.thisObject) as? Enum<*>)?.name
                    if (LauncherAnimationScene.entries.none { it.type == name } || client.invoke(chain.getArg(0)) == true) {
                        original
                    } else {
                        val rect = chain.getArg(1) as RectF
                        val icon = chain.getArg(2) as RectF
                        LauncherWindowTransition.windowAlpha(rect.width(), rect.height(), icon.width(), icon.height()) ?: original
                    }
                }.getOrElse { error ->
                    fail(error)
                    original
                }
            }
            val getType = updater.getDeclaredMethod("getMAnimType")
            val getClient = updater.getDeclaredMethod("getClientAnim")
            val iconAlpha = updater.getDeclaredMethod("getIconAlpha", Float::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
            installed += module.hook(iconAlpha).setId("launcher-icon-handoff").intercept { chain ->
                val original = chain.proceed()
                if (!enabled() || failed || chain.getArg(1) == true) return@intercept original
                runCatching {
                    val name = (getType.invoke(chain.thisObject) as? Enum<*>)?.name
                    if (LauncherAnimationScene.entries.none { it.type == name } || getClient.invoke(chain.thisObject) == true) {
                        original
                    } else {
                        LauncherWindowTransition.iconAlpha(chain.getArg(0) as Float, original as Float)
                    }
                }.getOrElse { error ->
                    fail(error)
                    original
                }
            }
            val preStartCallback = runCatching {
                loader.loadClass("com.android.launcher3.anim.OplusLauncherAppTransitionHelperV2\$CustomIOplusPreStartCallback")
            }.getOrNull()
            if (preStartCallback != null) {
                val preStartResult = preStartCallback.getDeclaredMethod("preStartResult", Boolean::class.javaPrimitiveType)
                installed += module.hook(preStartResult).setId("launcher-window-prestart").intercept { chain ->
                    if (enabled() && !failed && chain.getArg(0) == true) {
                        // Use the OEM cleanup path so a thumbnail cannot advance ahead of the real app surface.
                        chain.proceed(arrayOf(false))
                    } else {
                        chain.proceed()
                    }
                }
            }
            module.log(Log.INFO, "BetterColor", "Installed Launcher window handoff")
        }.onFailure { error ->
            installed.forEach { it.unhook() }
            fail(error)
        }
    }

    private fun fail(error: Throwable) {
        failed = true
        module.log(Log.WARN, "BetterColor", "Unable to apply Launcher window handoff", error)
    }
}
