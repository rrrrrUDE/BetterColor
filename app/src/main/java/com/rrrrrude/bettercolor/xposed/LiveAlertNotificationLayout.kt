package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.NotificationAvoidanceSpring
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.WeakHashMap
import kotlin.math.max

internal class LiveAlertNotificationLayout(private val module: BetterColorModule, private val hooks: CardBackgroundHooks) {
    private data class CardArea(val displayId: Int, val bounds: Rect)
    private data class CardWatch(
        val draw: ViewTreeObserver.OnPreDrawListener,
        val attach: View.OnAttachStateChangeListener,
        var areas: List<CardArea> = emptyList(),
    )
    private data class BannerMotion(
        val banner: WeakReference<View>, val helper: Any, val targetY: Field,
        val originalY: Float, val spring: NotificationAvoidanceSpring,
        val listener: ViewTreeObserver.OnPreDrawListener,
    )
    private val main = Handler(Looper.getMainLooper())
    private val cards = WeakHashMap<View, CardWatch>()
    private val rows = WeakHashMap<View, NotificationAvoidanceSpring>()
    private val hosts = WeakHashMap<ViewGroup, Unit>()
    private val banners = WeakHashMap<View, BannerMotion>()
    private var requestUpdate: Method? = null
    private var scheduled = false
    @Volatile private var closed = false
    private var lastFrame = 0L
    private var reportedCard = false
    private var reportedAvoidance = false
    private val applying = ThreadLocal<Boolean>()
    private val enabled get() = !closed && hooks.isEnabled(FeatureSetting.KeepLiveAlertWithNotification)
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == FeatureSetting.KeepLiveAlertWithNotification.key) main.post { schedule() }
    }
    private val frame = Choreographer.FrameCallback { time -> tick(time) }

    fun install(loader: ClassLoader) {
        runCatching {
            val stack = loader.loadClass("com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout")
            val row = loader.loadClass("com.android.systemui.statusbar.notification.row.ExpandableNotificationRow")
            val getState = row.getMethod("getViewState")
            val isPinned = row.getDeclaredMethod("isPinned")
            val state = loader.loadClass("com.android.systemui.statusbar.notification.stack.ViewState")
            val getY = state.getDeclaredMethod("getYTranslation")
            val setY = state.getDeclaredMethod("setYTranslation", Float::class.javaPrimitiveType)
            val getPanel = stack.getDeclaredMethod("getNotificationPanelController")
            val isCollapsed = getPanel.returnType.getMethod("isFullyCollapsed")
            requestUpdate = stack.getDeclaredMethod("requestChildrenUpdate\$1").apply { isAccessible = true }
            for (name in listOf("applyCurrentState\$2", "startAnimationToState\$1")) {
                check(hooks.intercept(stack.getDeclaredMethod(name)) { chain ->
                    if (closed || applying.get() == true) return@intercept chain.proceed()
                    val host = chain.thisObject as ViewGroup
                    hosts[host] = Unit
                    val originals = mutableListOf<Pair<Any, Float>>()
                    applying.set(true)
                    try {
                        runCatching { for (index in 0 until host.childCount) {
                            val child = host.getChildAt(index)
                            if (!row.isInstance(child) || isPinned.invoke(child) != true) continue
                            val viewState = getState.invoke(child) ?: continue
                            val original = getY.invoke(viewState) as Float
                            val location = IntArray(2).also(host::getLocationOnScreen)
                            val panel = getPanel.invoke(host)
                            val target = if (enabled && panel != null && isCollapsed.invoke(panel) == true) {
                                requiredOffset(child, location[1] + original)
                            } else 0f
                            val motion = rows.getOrPut(child) {
                                NotificationAvoidanceSpring().apply { snapTo(target) }
                            }
                            motion.target = target
                            val offset = if (enabled) max(target, motion.value) else 0f
                            if (offset > 0f) {
                                originals += viewState to original
                                setY.invoke(viewState, original + offset)
                            }
                            if (motion.value != target) schedule()
                        } }.onFailure {
                            module.log(Log.WARN, "BetterColor", "Unable to position heads-up notifications", it)
                            main.post { close() }
                        }
                        chain.proceed()
                    } finally {
                        originals.forEach { (viewState, original) ->
                            runCatching { setY.invoke(viewState, original) }
                                .onFailure { module.log(Log.WARN, "BetterColor", "Unable to restore notification state", it) }
                        }
                        applying.remove()
                    }
                }) { "Unable to hook notification state dispatcher $name" }
            }
            // Both state paths can be inlined into the OEM pre-draw dispatcher.
            module.deoptimize(stack.getDeclaredMethod("startAnimationToState\$1"))
            runCatching {
                loader.loadClass("com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout\$1")
                    .declaredMethods.filter { it.name.startsWith("onPreDraw") }.forEach { module.deoptimize(it) }
            }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to refresh optimized notification dispatcher", it) }
            installBanner(loader)
            hooks.preferences.registerOnSharedPreferenceChangeListener(listener)
            module.log(Log.INFO, "BetterColor", "Installed notification card avoidance hooks")
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to install Live Alert notification positioning", it) }
    }

    fun observeCard(view: View) {
        if (closed) return
        if (cards.containsKey(view)) {
            sampleCard(view)
            return
        }
        val weak = WeakReference(view)
        val update = ViewTreeObserver.OnPreDrawListener {
            weak.get()?.let(::sampleCard)
            true
        }
        val attach = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit
            override fun onViewDetachedFromWindow(view: View) {
                cards.remove(view)?.let {
                    if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnPreDrawListener(it.draw)
                }
                view.removeOnAttachStateChangeListener(this)
                schedule()
            }
        }
        cards[view] = CardWatch(update, attach)
        view.viewTreeObserver.addOnPreDrawListener(update)
        view.addOnAttachStateChangeListener(attach)
        sampleCard(view)
    }

    private fun sampleCard(view: View) {
        val display = view.display ?: return
        val rect = Rect()
        val areas = if (view.isShown && view.alpha > 0.01f && view.getGlobalVisibleRect(rect)) {
            val location = IntArray(2).also(view::getLocationOnScreen)
            // Global-visible coordinates belong to a window; notifications and cards use separate windows.
            val inWindow = IntArray(2).also(view::getLocationInWindow)
            rect.offset(location[0] - inWindow[0], location[1] - inWindow[1])
            listOf(CardArea(display.displayId, rect))
        } else emptyList()
        val previous = cards[view] ?: return
        if (previous.areas != areas) {
            previous.areas = areas
            if (areas.isNotEmpty() && !reportedCard) {
                reportedCard = true
                module.log(Log.INFO, "BetterColor", "Observed visible Live Alert card bounds")
            }
            schedule()
        }
    }

    private fun installBanner(loader: ClassLoader) {
        val type = loader.loadClass("com.oplus.systemui.notification.interruption.fullscreenbanner.view.FullScreenBannerContainer")
        val helperField = type.getDeclaredField("mHelper").apply { isAccessible = true }
        val helperType = loader.loadClass("com.oplus.systemui.notification.interruption.fullscreenbanner.FullScreenBannerHelper")
        val targetY = helperType.getDeclaredField("mTargetY").apply { isAccessible = true }
        hooks.intercept(type.getDeclaredMethod("onViewAttachedToWindow", View::class.java)) { chain ->
            val result = chain.proceed()
            val container = chain.thisObject as View
            val banner = chain.getArg(0) as View
            val weak = WeakReference(container)
            val update = ViewTreeObserver.OnPreDrawListener { weak.get()?.let(::updateBanner); true }
            runCatching {
                val motion = BannerMotion(WeakReference(banner), requireNotNull(helperField.get(container)), targetY, container.translationY,
                    NotificationAvoidanceSpring(), update)
                banners.put(container, motion)?.let { container.viewTreeObserver.removeOnPreDrawListener(it.listener) }
                container.viewTreeObserver.addOnPreDrawListener(update)
                updateBanner(container)
            }.onFailure {
                module.log(Log.WARN, "BetterColor", "Unable to track banner position", it)
                main.post { close() }
            }
            result
        }
        hooks.intercept(type.getDeclaredMethod("onViewDetachedFromWindow", View::class.java)) { chain ->
            val container = chain.thisObject as View
            banners.remove(container)?.let {
                container.viewTreeObserver.removeOnPreDrawListener(it.listener)
                container.translationY = it.originalY
            }
            chain.proceed()
        }
    }

    private fun updateBanner(container: View) {
        if (closed) return
        runCatching { positionBanner(container) }.onFailure {
            module.log(Log.WARN, "BetterColor", "Unable to position banner", it)
            main.post { close() }
        }
    }

    private fun positionBanner(container: View) {
        val motion = banners[container] ?: return
        val banner = motion.banner.get() ?: return
        val position = IntArray(2).also(container::getLocationOnScreen)
        val nativeTop = position[1] - container.translationY + motion.originalY + motion.targetY.getInt(motion.helper)
        val target = if (enabled) requiredOffset(banner, nativeTop) else 0f
        motion.spring.target = target
        val offset = if (enabled) max(target, motion.spring.value) else 0f
        container.translationY = motion.originalY + offset
        if (motion.spring.value != target) schedule()
    }

    private fun requiredOffset(view: View, nativeTop: Float): Float {
        if (!nativeTop.isFinite() || view.display == null) return 0f
        val location = IntArray(2).also(view::getLocationOnScreen)
        val gap = view.resources.displayMetrics.density * 8f
        val bottom = cards.values.asSequence().flatMap { it.areas.asSequence() }.filter {
            it.displayId == view.display.displayId && it.bounds.left < location[0] + view.width && it.bounds.right > location[0]
        }.maxOfOrNull { it.bounds.bottom } ?: return 0f
        val offset = (bottom + gap - nativeTop).coerceAtLeast(0f)
        if (offset > 0f && !reportedAvoidance) {
            reportedAvoidance = true
            module.log(Log.INFO, "BetterColor", "Applied Live Alert notification avoidance")
        }
        return offset
    }

    private fun schedule() {
        if (closed || scheduled) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private fun tick(time: Long) {
        scheduled = false
        if (closed) return
        val seconds = if (lastFrame == 0L) 1f / 60 else (time - lastFrame) / 1_000_000_000f
        lastFrame = time
        var moving = false
        rows.entries.removeAll { !it.key.isAttachedToWindow }
        rows.values.forEach { if (it.advance(seconds)) moving = true }
        banners.toList().forEach { (view, motion) ->
            if (motion.spring.advance(seconds)) moving = true
            updateBanner(view)
        }
        hosts.keys.toList().filter(View::isAttachedToWindow).forEach { host ->
            runCatching { requestUpdate?.invoke(host) }
                .onFailure { module.log(Log.WARN, "BetterColor", "Unable to update notification layout", it) }
        }
        if (moving) schedule() else lastFrame = 0
    }

    fun close() {
        if (closed) return
        closed = true
        hooks.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        fun restore() {
            Choreographer.getInstance().removeFrameCallback(frame)
            cards.forEach { (view, watch) ->
                if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnPreDrawListener(watch.draw)
                view.removeOnAttachStateChangeListener(watch.attach)
            }
            cards.clear()
            banners.forEach { (view, motion) ->
                if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnPreDrawListener(motion.listener)
                view.translationY = motion.originalY
            }
            banners.clear()
            hosts.keys.toList().forEach { runCatching { requestUpdate?.invoke(it) }.onFailure { Log.w("BetterColor", "Unable to restore notification position", it) } }
            rows.clear()
        }
        if (Looper.myLooper() == main.looper) restore() else main.post { restore() }
    }
}
