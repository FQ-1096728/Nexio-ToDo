package com.youxu.todo.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.haooz.nexioui.overscroll.OverscrollMath
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 主界面横向切页状态（复刻 Nexio课程表 的 PageSwitchState）：
 * - 底栏点击切页走 [SwitchSpecPages]：无回弹弹簧（stiffness = 320）驱动整条页面横带平移；
 * - 左右滑动切页走独立手势：拖动期阻尼越界，松手后走 [SnapSpecPages]（stiffness = 300）+ 初速度落页；
 * 两种切换动画使用各自独立的弹簧参数，互不共用。
 */
@Stable
class PageSwitchState(initialPage: Int) {
    /** 页间位置。 */
    internal val position = Animatable(initialPage.toFloat())

    /** 越界位移（相对边界，带符号）；屏上位置 = [position] + 它。 */
    internal var edgeExtra by mutableFloatStateOf(0f)

    /** 拖动期未阻尼的手指位置。 */
    internal var dragRaw by mutableFloatStateOf(initialPage.toFloat())

    internal var dragging by mutableStateOf(false)
    internal var settleJob by mutableStateOf<Job?>(null)

    /** 已下令的目标页。 */
    internal var commanded by mutableIntStateOf(initialPage)

    /** 落页协程作用域。 */
    internal var scope: CoroutineScope? = null

    /** 页数，只用于夹限。 */
    var pageCount: Int = 1

    /** 上一次落定的页号。 */
    private var settledBacking by mutableIntStateOf(initialPage)
    val settledPage: Int get() = settledBacking

    internal val lastPage: Int get() = (pageCount - 1).coerceAtLeast(0)
    internal val last: Float get() = lastPage.toFloat()

    /** 屏上位置（页，小数）。 */
    internal val visual: Float
        get() = if (dragging) resistEdge(dragRaw, last) else position.value + edgeExtra

    private val pageIndexState = derivedStateOf {
        visual.roundToInt().coerceIn(0, lastPage)
    }
    private val animatingState = derivedStateOf {
        dragging || settleJob?.isActive == true || position.isRunning
    }

    /** 当前页（过半即翻）。 */
    val currentPage: Int get() = pageIndexState.value

    /** 相对当前页的偏移，取值 -0.5..0.5。 */
    val offsetFraction: Float
        get() {
            val shown = visual
            return shown - shown.roundToInt()
        }

    /** 是否正在拖动或播放动画。 */
    val isAnimating: Boolean get() = animatingState.value

    /** 底栏点击切页：使用 [SwitchSpecPages]（无回弹、stiffness 320）；目标变化会取消上一条动画。 */
    suspend fun animateTo(page: Int, animationSpec: AnimationSpec<Float> = SwitchSpecPages) {
        val target = page.coerceIn(0, lastPage)
        if (commanded == target && position.isRunning) return
        commanded = target
        settleJob?.cancel()
        settleJob = null
        if (edgeExtra != 0f) {
            position.snapTo(position.value + edgeExtra)
            edgeExtra = 0f
        }
        if (position.value != target.toFloat()) {
            position.animateTo(target.toFloat(), animationSpec)
        }
        land()
    }

    /** 无动画落到指定页。 */
    suspend fun snapTo(page: Int) {
        val target = page.coerceIn(0, lastPage)
        commanded = target
        settleJob?.cancel()
        settleJob = null
        edgeExtra = 0f
        dragging = false
        position.snapTo(target.toFloat())
        settledBacking = target
    }

    /** 停止动画，停在当前值。 */
    suspend fun cancel() {
        settleJob?.cancel()
        settleJob = null
        position.stop()
    }

    // ───────────────── 左右滑动（独立于底栏点击动画） ─────────────────

    internal fun beginDrag() {
        settleJob?.cancel()
        settleJob = null
        scope?.launch { position.stop() }
        dragRaw = rawFromDisplay(position.value + edgeExtra, last)
        edgeExtra = 0f
        dragging = true
    }

    /** [deltaPages] 为未阻尼的手指位移（正 = 页码变大）。 */
    internal fun dragBy(deltaPages: Float) {
        dragRaw = (dragRaw + deltaPages).coerceIn(-PAGE_RANGE, last + PAGE_RANGE)
    }

    private fun CoroutineScope.launchSettle(block: suspend CoroutineScope.() -> Unit) {
        var job: Job? = null
        val started = launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } finally {
                if (settleJob === job) settleJob = null
            }
        }
        job = started
        settleJob = started
        started.start()
    }

    /**
     * 左右滑动松手落页，返回落点页。
     * 手势落页独立使用 [SnapSpecPages] 与松手初速度，不与底栏点击的 [SwitchSpecPages] 共用动画。
     */
    internal fun release(velocityPages: Float, pageWidthPx: Float): Int {
        if (!dragging) return currentPage
        val last = last
        val widthPx = pageWidthPx.coerceAtLeast(1f)
        val releasedPos = resistEdge(dragRaw, last)
        val thisScope = scope
        val edgePage = when {
            releasedPos < 0f -> 0
            releasedPos > last -> lastPage
            else -> -1
        }
        settleJob?.cancel()
        if (edgePage >= 0) {
            commanded = edgePage
            thisScope?.launchSettle {
                position.snapTo(edgePage.toFloat())
                edgeExtra = releasedPos - edgePage
                dragging = false
                OverscrollMath.settle(
                    from = edgeExtra * widthPx,
                    initialVelocity = OverscrollMath.settleVelocity(velocityPages * widthPx),
                ) { offsetPx -> edgeExtra = offsetPx / widthPx }
                edgeExtra = 0f
                settledBacking = edgePage
            }
            return edgePage
        }
        val anchor = dragRaw.roundToInt().coerceIn(0, lastPage)
        val projected = releasedPos + velocityPages * FLING_PROJECTION_SECONDS
        val target = projected.roundToInt().coerceIn(
            (anchor - 1).coerceAtLeast(0),
            (anchor + 1).coerceAtMost(lastPage),
        )
        commanded = target
        thisScope?.launchSettle {
            position.snapTo(releasedPos)
            dragging = false
            val limit = abs(target - releasedPos) * SETTLE_VELOCITY_PER_PAGE
            position.animateTo(
                targetValue = target.toFloat(),
                animationSpec = SnapSpecPages,
                initialVelocity = velocityPages.coerceIn(-limit, limit),
            )
            settledBacking = target
        }
        return target
    }

    private fun land() {
        if (dragging) return
        settledBacking = position.value.roundToInt().coerceIn(0, lastPage)
    }
}

@Composable
fun rememberPageSwitchState(initialPage: Int): PageSwitchState {
    val scope = rememberCoroutineScope()
    return remember(scope) { PageSwitchState(initialPage).also { it.scope = scope } }
}

/** 越界段的屏上位移（阻尼后）。 */
private fun resistEdge(raw: Float, lastPage: Float): Float {
    val over = when {
        raw < 0f -> raw
        raw > lastPage -> raw - lastPage
        else -> return raw
    }
    val damped = OverscrollMath.dampedDistance(over, PAGE_RANGE)
    return if (over < 0f) damped else lastPage + damped
}

/** 屏上位移 → 等效手指位移。 */
private fun rawFromDisplay(shown: Float, lastPage: Float): Float = when {
    shown < 0f -> OverscrollMath.rawDistance(shown, PAGE_RANGE)
    shown > lastPage -> lastPage + OverscrollMath.rawDistance(shown - lastPage, PAGE_RANGE)
    else -> shown
}

/** 底栏点击切页曲线（页单位，与 Nexio课程表 SwitchSpecPages 一致）。 */
private val SwitchSpecPages: AnimationSpec<Float> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 320f,
    visibilityThreshold = 5e-5f,
)

/** 左右滑动松手落页吸附曲线（与 Nexio课程表 SnapSpecPages 一致，独立于底栏点击）。 */
private val SnapSpecPages: AnimationSpec<Float> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 300f,
    visibilityThreshold = 5e-5f,
)

/** 越界阻尼归一化基准（页）。 */
private const val PAGE_RANGE = 1f

/** 松手速度折算位移的等效时长（秒）。 */
private const val FLING_PROJECTION_SECONDS = 0.35f

/** 收尾弹簧初速的每页距离上限（页/秒/页）。 */
private const val SETTLE_VELOCITY_PER_PAGE = 3.2f

/**
 * 横向平铺 [pageCount] 页（复刻 Nexio课程表 的 HorizontalPageSwitch）：
 * 切页只做整条页面横带的平移（`translationX = -position * pageWidth`），不做淡入 / 缩放；
 * 底栏点击通过 [PageSwitchState.animateTo] 驱动，左右滑动通过独立的拖动手势驱动。
 */
@Composable
fun HorizontalPageSwitch(
    state: PageSwitchState,
    pageCount: Int,
    modifier: Modifier = Modifier,
    swipeEnabled: Boolean = true,
    onGestureStart: () -> Unit = {},
    onGestureEnd: (Int) -> Unit = {},
    content: @Composable (Int) -> Unit,
) {
    state.pageCount = pageCount.coerceAtLeast(1)

    LaunchedEffect(state.pageCount) {
        if (!state.dragging && state.position.value > state.last) state.snapTo(state.lastPage)
    }

    BoxWithConstraints(modifier.clipToBounds()) {
        val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val pos: () -> Float = { state.visual }
        val dragModifier = if (!swipeEnabled) {
            Modifier
        } else {
            Modifier.horizontalPageDragGesture(
                state = state,
                pageWidthPx = pageWidthPx,
                onGestureStart = onGestureStart,
                onGestureEnd = onGestureEnd,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(dragModifier)
                // 位置只在绘制期读取：整条横带纯平移，不触发逐帧重组
                .graphicsLayer { translationX = -pos() * pageWidthPx },
        ) {
            Pages(
                pageCount = pageCount.coerceAtLeast(1),
                content = content,
            )
        }
    }
}

/** 左右滑动切页手势：横向拖动跟手（阻尼越界），松手按速度投影 + [SnapSpecPages] 落页。 */
private fun Modifier.horizontalPageDragGesture(
    state: PageSwitchState,
    pageWidthPx: Float,
    onGestureStart: () -> Unit,
    onGestureEnd: (Int) -> Unit,
): Modifier = pointerInput(state, pageWidthPx) {
    awaitPointerEventScope {
        val slop = viewConfiguration.touchSlop
        var pointer: PointerId? = null
        var downX = 0f
        var downY = 0f
        var lastX = 0f
        var lastY = 0f
        var lastT = 0L
        var velocity = 0f
        var dragging = false
        // 本次手势一旦纵向滚动就锁死为纵向，避免「先上滑再下滑」把页面翻走
        var verticalClaimed = false

        fun finish() {
            if (dragging) onGestureEnd(state.release(-velocity / pageWidthPx, pageWidthPx))
            dragging = false
            pointer = null
            velocity = 0f
            verticalClaimed = false
        }

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            // 还没起拖时，新按下的手指优先
            if (!dragging && event.changes.any {
                    it.changedToDown() && !it.isConsumed && it.id != pointer
                }
            ) {
                pointer = null
            }
            val change = if (pointer == null) {
                event.changes.firstOrNull { it.pressed && !it.isConsumed }
            } else {
                event.changes.firstOrNull { it.id == pointer }
            }
            if (change == null || change.isConsumed) {
                finish()
                continue
            }
            if (pointer == null) {
                pointer = change.id
                downX = change.position.x
                downY = change.position.y
                lastX = downX
                lastY = downY
                lastT = change.uptimeMillis
                velocity = 0f
                verticalClaimed = false
            }
            if (!change.pressed) {
                finish()
                continue
            }
            val totalX = change.position.x - downX
            val totalY = change.position.y - downY
            lastY = change.position.y
            if (!dragging) {
                // 纵向主导时整段留给列表滚动，不抢上下滑
                if (!verticalClaimed && abs(totalX) > slop && abs(totalX) > abs(totalY) * 1.2f) {
                    dragging = true
                    state.beginDrag()
                    onGestureStart()
                    state.dragBy(-totalX / pageWidthPx)
                    lastX = change.position.x
                    lastT = change.uptimeMillis
                } else if (abs(totalY) > slop) {
                    verticalClaimed = true
                }
            } else {
                val dx = change.position.x - lastX
                val dt = (change.uptimeMillis - lastT).coerceAtLeast(1L)
                velocity = dx / dt * 1000f
                state.dragBy(-dx / pageWidthPx)
                lastX = change.position.x
                lastT = change.uptimeMillis
                change.consume()
            }
        }
    }
}

/**
 * 横向并排摆放全部页面（本应用固定 3 页），坐标用绝对页号。
 * 三页常驻组合：底栏跨页点击（如今日 → 日历）时整条横带平移不会在动画中途临时组合新页，保证平移连续顺滑。
 */
@Composable
private fun Pages(
    pageCount: Int,
    content: @Composable (Int) -> Unit,
) {
    val lastPage = (pageCount - 1).coerceAtLeast(0)
    Layout(
        content = {
            for (index in 0..lastPage) {
                key(index) {
                    Box(Modifier.fillMaxSize()) {
                        content(index)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val pageWidth = constraints.maxWidth
        val pageHeight = constraints.maxHeight
        val placeables = measurables.map {
            it.measure(Constraints.fixed(pageWidth, pageHeight))
        }
        layout(pageWidth, pageHeight) {
            placeables.forEachIndexed { i, placeable ->
                placeable.place(i * pageWidth, 0)
            }
        }
    }
}
