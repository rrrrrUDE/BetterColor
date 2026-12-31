package com.rrrrrude.bettercolor.xposed

import android.appwidget.AppWidgetHostView
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.LauncherAnimationSource
import io.github.libxposed.api.XposedInterface.HookHandle
import java.util.WeakHashMap

internal class LauncherAnimationSources(private val module: BetterColorModule) {
    private val sets = WeakHashMap<Any, LauncherAnimationSource>()
    private val animations = WeakHashMap<Any, LauncherAnimationSource>()

    fun source(instance: Any?): LauncherAnimationSource? = synchronized(animations) { animations[instance] }

    fun install(loader: ClassLoader, rectType: Class<*>, refresh: (Any) -> Unit) {
        val installed = mutableListOf<HookHandle>()
        runCatching {
            val setType = loader.loadClass("com.android.quickstep.util.animation.MultiAnimatorSet")
            val recordType = loader.loadClass("com.android.quickstep.util.animation.AnimationRecord")
            val itemType = loader.loadClass("com.android.launcher3.model.data.ItemInfo")
            val container = itemType.getField("container")
            val location = itemType.getMethod("getAppLocationType")
            val getRect = setType.getDeclaredMethod("getRectFSpringAnim")
            val play = setType.getDeclaredMethod("play", rectType)
            val recordConstructor = recordType.declaredConstructors.single {
                it.parameterCount == 3 && it.parameterTypes[0] == setType && it.parameterTypes[2] == View::class.java
            }
            fun sourceOf(view: View?): LauncherAnimationSource? {
                var parent = view
                var taggedItem: Any? = null
                while (parent != null) {
                    if (parent is AppWidgetHostView) return LauncherAnimationSource.Widget
                    if (taggedItem == null) taggedItem = parent.tag?.takeIf { itemType.isInstance(it) }
                    parent = parent.parent as? View
                }
                val item = taggedItem ?: return null
                val position = (location.invoke(item) as? Enum<*>)?.name
                return when {
                    position?.startsWith("DRAWER") == true -> LauncherAnimationSource.Drawer
                    container.getInt(item) == -101 -> LauncherAnimationSource.Dock
                    container.getInt(item) >= 0 -> LauncherAnimationSource.Folder
                    else -> null
                }
            }
            installed += module.hook(recordConstructor).setId("launcher-animation-record-source").intercept { chain ->
                val result = chain.proceed()
                runCatching {
                    val set = chain.getArg(0)
                    val source = sourceOf(chain.getArg(2) as? View)
                    synchronized(sets) {
                        if (source == null) sets.remove(set) else sets[set] = source
                    }
                    getRect.invoke(set)?.let { animation ->
                        synchronized(animations) {
                            if (source == null) animations.remove(animation) else animations[animation] = source
                        }
                        refresh(animation)
                    }
                }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to identify Launcher animation source", it) }
                result
            }
            installed += module.hook(play).setId("launcher-animation-source").intercept { chain ->
                runCatching {
                    val source = synchronized(sets) { sets[chain.thisObject] }
                    val animation = chain.getArg(0)
                    synchronized(animations) {
                        if (source == null) animations.remove(animation) else animations[animation] = source
                    }
                }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to associate Launcher animation source", it) }
                chain.proceed()
            }
        }.onFailure {
            installed.forEach { handle -> handle.unhook() }
            clear()
            module.log(Log.WARN, "BetterColor", "Unable to install Launcher animation sources", it)
        }
    }

    fun clear() {
        synchronized(sets) { sets.clear() }
        synchronized(animations) { animations.clear() }
    }
}
