
package com.qq667966.surfingallinone

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.extra.SuperBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.*
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * True Miuix rewrite (v3.0.0). Page structure follows the official
 * compose-miuix-ui/miuix example app (v0.8.8): Scaffold + TopAppBar with
 * MiuixScrollBehavior + LazyColumn + SmallTitle + Card(12dp) + Super*
 * rows, bottom NavigationBar + HorizontalPager, SuperBottomSheet,
 * SnackbarHost, FloatingActionButton. Logic/state/backend reuse the
 * Java implementation unchanged for data compatibility.
 */
class MainActivity : ComponentActivity() {
    // page=nodes/subs_add (tile/widget/shortcut) + install-config deep
    // link, cold and warm (singleTop onNewIntent) alike (P0-1/2).
    private val navRequest = mutableStateOf<Pair<String, Int>>("" to 0)
    private fun handleIntent(i: Intent?) {
        val page = i?.getStringExtra("page") ?: ""
        val url = i?.data?.getQueryParameter("url") ?: ""
        when {
            i?.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES" ->
                navRequest.value = "page:home" to navRequest.value.second + 1
            url.isNotEmpty() -> navRequest.value = "deeplink:$url" to navRequest.value.second + 1
            page.isNotEmpty() -> navRequest.value = "page:$page" to navRequest.value.second + 1
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appCtx = applicationContext
        handleIntent(intent)
        setContent {
            // Miuix SuperBottomSheet uses NavigationBackHandler, which needs
            // LocalNavigationEventDispatcherOwner. activity 1.11's
            // ComponentActivity does not provide it (crash on sheet open),
            // so provide an owner explicitly at the root.
            val navOwner = rememberNavigationEventDispatcherOwner(parent = null)
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides navOwner) {
                val controller = remember { ThemeController(ColorSchemeMode.System) }
                MiuixTheme(controller = controller) {
                    AppRoot(navRequest.value)
                }
            }
        }
    }
}

lateinit var appCtx: Context

// 豆姐 token 数值表（浅/深两套），状态色 ok/warn/bad/off，accent 只给可点/选中。
@Composable fun okColor() = if (isSystemInDarkTheme()) Color(0xFF34C759) else Color(0xFF16A34A)
@Composable fun warnColor() = if (isSystemInDarkTheme()) Color(0xFFF5A524) else accentColor()
@Composable fun badColor() = if (isSystemInDarkTheme()) Color(0xFFFF5C5C) else Color(0xFFDC2626)
@Composable fun offColor() = if (isSystemInDarkTheme()) Color(0xFF7A8494) else Color(0xFF9AA3AF)
@Composable fun accentColor() = if (isSystemInDarkTheme()) Color(0xFF5B8CFF) else Color(0xFF2563EB)
@Composable fun accentSoft() = if (isSystemInDarkTheme()) Color(0xFF1E2A45) else Color(0xFFEAF0FE)
@Composable fun surface2Color() = if (isSystemInDarkTheme()) Color(0xFF22262F) else Color(0xFFEEF0F3)
@Composable fun borderColor() = if (isSystemInDarkTheme()) Color(0xFF2A2F39) else Color(0xFFE3E6EB)
@Composable fun text2Color() = if (isSystemInDarkTheme()) Color(0xFFA7B0BD) else Color(0xFF5C6572)

// vc54 开关/重启图标重设计（排版不变，只换图标 UI）：
// 电源=标准电源符号（竖线+270°圆弧，缺口对齐竖线）；
// 重启=300°环形箭头+实心箭头+中心圆点，与刷新/电源都区分。
val PowerIcon: ImageVector by lazy {
    ImageVector.Builder("Power", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Transparent), stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 3.6f); lineTo(12f, 11f)
            moveTo(7.5f, 6.6f)
            arcTo(7f, 7f, 0f, true, false, 16.5f, 6.6f)
        }
    }.build()
}
val RestartIcon: ImageVector by lazy {
    ImageVector.Builder("Restart", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Transparent), stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
            moveTo(16.6f, 7.9f)
            arcTo(6.5f, 6.5f, 0f, true, false, 18.5f, 12.5f)
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(19.8f, 4.6f); lineTo(19.6f, 9.8f); lineTo(15f, 7.7f); close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 11.1f)
            arcTo(1.4f, 1.4f, 0f, true, true, 12f, 13.9f)
            arcTo(1.4f, 1.4f, 0f, true, true, 12f, 11.1f)
            close()
        }
    }.build()
}

// ===== v3.2.5 二级统一（豆姐定版 2026-12-23）=====
// 仅代理策略组=近全高底部弹窗；节点/用户/订阅/规则/设置=整页。
// 共用组件：浅灰底+白分组卡圆角20、行高64、图标底座40、标题16
// 副字13单行省略、分隔线缩进72、延迟四色、底部整宽添加主按钮。
// 动效：弹窗280ms（SuperBottomSheet）/整页推入300ms/按压0.98。
@Composable fun secondaryBg() = if (isSystemInDarkTheme()) Color(0xFF101216) else Color(0xFFF2F3F5)
@Composable fun groupCardColor() = if (isSystemInDarkTheme()) Color(0xFF1C1F26) else Color.White
@Composable fun orangeColor() = if (isSystemInDarkTheme()) Color(0xFFFF9F0A) else Color(0xFFEA7A00)
@Composable fun GroupCard(modifier: Modifier = Modifier,
                        content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
        .background(groupCardColor())
        .border(1.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.04f),
            androidx.compose.foundation.shape.RoundedCornerShape(22.dp)),
        content = content)
}
@Composable fun BottomAddButton(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(secondaryBg())
        .padding(horizontal = 16.dp, vertical = 12.dp)) {
        Box(Modifier.fillMaxWidth().height(54.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .background(accentColor()).clickable(onClick = onClick),
            contentAlignment = Alignment.Center) {
            Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
@Composable fun IconActionButton(icon: androidx.compose.ui.graphics.vector.ImageVector,
                               desc: String, enabled: Boolean = true,
                               onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape)
        .background(groupCardColor())
        .border(1.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f), CircleShape)
        .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = desc, modifier = Modifier.size(21.dp),
            tint = if (enabled) accentColor() else offColor())
    }
}
/** 整页二级：返回+左对齐大标题，右上只放最高频一个操作，
 *  底部可选整宽添加主按钮；推入300ms。 */
@Composable fun SecondaryPage(
    title: String, onBack: () -> Unit,
    topAction: @Composable () -> Unit = {},
    bottomAddText: String? = null, onBottomAdd: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    // 二级整页自己接管返回回首页，不只靠根 BackHandler 路由状态。
    BackHandler { onBack() }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(if (entered) 1f else 0f, tween(300), label = "pageA")
    val dx by animateFloatAsState(if (entered) 0f else 64f,
        tween(300, easing = FastOutSlowInEasing), label = "pageX")
    Column(Modifier.fillMaxSize().background(secondaryBg())
        .graphicsLayer { this.alpha = alpha; translationX = dx; scaleX = 0.985f + 0.015f * alpha; scaleY = 0.985f + 0.015f * alpha }) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 112.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(groupCardColor())
                .border(1.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.05f), CircleShape)
                .clickable(onClick = onBack),
                contentAlignment = Alignment.Center) {
                Icon(MiuixIcons.Back, contentDescription = "返回",
                    modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            topAction()
        }
        Column(Modifier.weight(1f), content = content)
        if (bottomAddText != null) BottomAddButton(bottomAddText, onBottomAdd)
    }
}
@Composable fun SheetHint(text: String, modifier: Modifier = Modifier) {
    Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = text2Color(),
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}
@Composable fun CompactPill(text: String, enabled: Boolean = true,
                          danger: Boolean = false, selected: Boolean = false,
                          dense: Boolean = false,
                          modifier: Modifier = Modifier,
                          onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(120), label = "pillS")
    val fg = when { !enabled -> offColor(); danger -> badColor()
        selected -> Color.White; else -> accentColor() }
    val bg by animateColorAsState(
        when { danger -> badColor().copy(alpha = 0.10f)
            selected -> accentColor(); else -> accentSoft() }, tween(220), label = "pillBg")
    Box(modifier.height(36.dp).scale(scale).clip(CircleShape).background(bg)
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
        .padding(horizontal = if (dense) 8.dp else 14.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = if (dense) 12.5.sp else 13.5.sp,
            fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
    }
}
// 图标胶囊：图标 + 可选小字（排序/暂停等工具栏动作，紧凑不溢出）
@Composable fun IconPill(icon: androidx.compose.ui.graphics.vector.ImageVector,
                       desc: String, label: String? = null,
                       selected: Boolean = false, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "iconPillS")
    val fg = if (selected) Color.White else accentColor()
    val bg by animateColorAsState(
        if (selected) accentColor() else accentSoft(), tween(220), label = "iconPillBg")
    Row(Modifier.height(36.dp).scale(scale).clip(CircleShape).background(bg)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
        .padding(horizontal = if (label != null) 11.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = desc, modifier = Modifier.size(18.dp), tint = fg)
        if (label != null) {
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                color = fg, maxLines = 1)
        }
    }
}
@Composable fun MiniAction(text: String, danger: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.height(30.dp).clip(CircleShape).background(surface2Color())
        .clickable(onClick = onClick).padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = if (danger) badColor() else text2Color(), maxLines = 1)
    }
}
@Composable fun AddIconButton(desc: String = "添加", onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, tween(120), label = "addS")
    Box(Modifier.size(36.dp).scale(scale).clip(CircleShape).background(accentSoft())
        .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(MiuixIcons.Add, contentDescription = desc, modifier = Modifier.size(20.dp),
            tint = accentColor())
    }
}
@Composable fun SheetSearch(value: String, onValueChange: (String) -> Unit,
                          label: String, modifier: Modifier = Modifier,
                          height: androidx.compose.ui.unit.Dp = 48.dp) {
    // 整行胶囊搜索（定版）：白底/深色卡底 + 搜索图标
    Row(modifier.height(height).clip(CircleShape).background(groupCardColor())
        .border(1.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f), CircleShape)
        .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(MiuixIcons.Search, null, modifier = Modifier.size(19.dp), tint = text2Color())
        Spacer(Modifier.width(9.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(label, fontSize = 15.sp, color = offColor())
            BasicTextField(value = value, onValueChange = onValueChange, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp,
                    color = MiuixTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(accentColor()),
                modifier = Modifier.fillMaxWidth())
        }
        if (value.isNotEmpty()) {
            Box(Modifier.size(32.dp).clip(CircleShape)
                .clickable { onValueChange("") }, contentAlignment = Alignment.Center) {
                Icon(MiuixIcons.Close, contentDescription = "清空",
                    modifier = Modifier.size(16.dp), tint = text2Color())
            }
        }
    }
}
@Composable fun SearchActionRow(query: String, onQuery: (String) -> Unit, label: String,
                              actionText: String? = null, actionEnabled: Boolean = true,
                              onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SheetSearch(query, onQuery, label, Modifier.weight(1f))
        if (actionText != null) {
            Spacer(Modifier.width(10.dp))
            CompactPill(actionText, enabled = actionEnabled, onClick = onAction)
        }
    }
}
@Composable fun SectionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = text2Color(),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), maxLines = 1,
        overflow = TextOverflow.Ellipsis)
}
@Composable fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 72.dp, end = 16.dp).height(1.dp)
        .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f)))
}
@Composable fun Chevron() {
    Text("›", fontSize = 17.sp, fontWeight = FontWeight.Bold,
        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.35f))
}
@Composable fun IconBase(icon: androidx.compose.ui.graphics.vector.ImageVector,
                       tint: Color = Color.Unspecified) {
    val c = if (tint == Color.Unspecified) accentColor() else tint
    Box(Modifier.size(40.dp)
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        .background(c.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, modifier = Modifier.size(22.dp), tint = c)
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun UnifiedRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String, summary: String = "",
    titleMaxLines: Int = 1, summaryMaxLines: Int = 1,
    iconTint: Color = Color.Unspecified, selected: Boolean = false,
    onClick: (() -> Unit)? = null, onLongClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && onClick != null) 0.98f else 1f,
        tween(120), label = "rowS")
    val rowBg by animateColorAsState(
        if (selected) accentSoft() else Color.Transparent, tween(220), label = "rowBg")
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).scale(scale).background(rowBg)
        .then(if (onClick != null) Modifier.combinedClickable(
            interactionSource = src, indication = null,
            onClick = onClick, onLongClick = onLongClick) else Modifier)
        .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconBase(icon, iconTint)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = titleMaxLines, overflow = TextOverflow.Ellipsis)
            if (summary.isNotEmpty()) Text(summary, fontSize = 13.sp,
                fontWeight = FontWeight.Medium, color = text2Color(),
                maxLines = summaryMaxLines, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}
@Composable fun UnifiedSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String, summary: String, checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    UnifiedRow(icon, title, summary,
        onClick = { onCheckedChange(!checked) }) {
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
@Composable fun DelayPill(delay: Int?, text: String? = null) {
    val fg = when {
        text != null -> accentColor()
        delay == null -> offColor()
        delay < 100 -> okColor(); delay <= 300 -> accentColor()
        delay <= 800 -> orangeColor(); else -> badColor()
    }
    Box(Modifier.clip(CircleShape).background(fg.copy(alpha = 0.13f))
        .padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text ?: delay?.let { "${it}ms" } ?: "—", fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}
@Composable fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth()
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.055f))
        .padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, label ->
            val sel = i == selected
            val bg by animateColorAsState(
                if (sel) MiuixTheme.colorScheme.surface else Color.Transparent,
                tween(220, easing = FastOutSlowInEasing), label = "segBg")
            val fg by animateColorAsState(
                if (sel) accentColor()
                else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                tween(120), label = "segFg")
            Box(Modifier.weight(1f)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .background(bg).clickable { onSelect(i) }
                .padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                Text(label, fontSize = 14.5.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = fg)
            }
        }
    }
}


/** vc54 下滑关闭重做（老大定：快速下滑不关闭、只看位置阈值、
 *  正常回弹不关闭）。
 *  查 Miuix 0.8.8 源码实锤：SuperBottomSheet settle 是位置 150dp
 *  或下甩速度超阈值任一触发关闭，且父级 onPreFling 先于内容守卫
 *  执行，外部守卫吃不掉速度——快速下滑必关，改阈值/死区都治不好。
 *  故 AppSheet 改自研（Compose AnchoredDraggable 式位置锚定思路）：
 *  内容先滚、到顶余量 0.55 阻尼跟手下拉；松手只按位移判定，
 *  超 150dp 才关闭，未超弹簧回弹；速度一律吃掉、不参与判定。
 *  拖拽条/标题区 1:1 跟手，同一位置阈值。点空白/返回关闭不变。 */
@Composable
fun AppSheet(show: Boolean = true, title: String, onDismissRequest: () -> Unit,
             endAction: (@Composable () -> Unit)? = null,
             content: @Composable () -> Unit) {
    var alive by remember { mutableStateOf(show) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = with(density) { 150.dp.toPx() }
    val offset = remember { Animatable(1200f) }
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            offset.animateTo(1400f, tween(240, easing = FastOutSlowInEasing))
            alive = false
            latestDismiss()
        }
    }
    fun settle() {
        if (closing) return
        if (offset.value > thresholdPx) close()
        else scope.launch {
            offset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 380f))
        }
    }
    LaunchedEffect(show) {
        if (show) {
            alive = true; closing = false
            offset.snapTo(1200f)
            offset.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        }
    }
    BackHandler(enabled = alive && !closing) { close() }
    if (!alive) return
    val scrimAlpha by animateFloatAsState(if (closing) 0f else 0.45f,
        tween(260), label = "sheetScrim")
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset,
                                     source: NestedScrollSource): Offset {
                if (available.y < 0f && offset.value > 0f) {
                    val consume = maxOf(available.y, -offset.value)
                    scope.launch { offset.snapTo(offset.value + consume) }
                    return Offset(0f, consume)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset,
                                      source: NestedScrollSource): Offset {
                if (available.y <= 0f) return Offset.Zero
                val target = offset.value + available.y * 0.55f
                scope.launch { offset.snapTo(target) }
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset.value > 0f) { settle(); return available }
                return Velocity.Zero
            }
            override suspend fun onPostFling(consumed: Velocity,
                                             available: Velocity): Velocity {
                if (offset.value > 0f) { settle(); return available }
                return Velocity.Zero
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(interactionSource = remember { MutableInteractionSource() },
                indication = null) { close() })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .heightIn(max = 880.dp)
            .graphicsLayer { translationY = offset.value }
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = 24.dp, topEnd = 24.dp))
            .background(groupCardColor())
            .clickable(interactionSource = remember { MutableInteractionSource() },
                indication = null) {}) {
            Column(Modifier.fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { settle() },
                        onDragCancel = { settle() }) { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            offset.snapTo((offset.value + dragAmount).coerceAtLeast(0f))
                        }
                    }
                }) {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.width(38.dp).height(5.dp).clip(CircleShape)
                        .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.18f)))
                }
                Row(Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    endAction?.invoke()
                }
            }
            Box(Modifier.nestedScroll(connection)) { content() }
        }
    }
}

/** 危险动作统一确认（P0-11）：删除/恢复/断开全部等先确认再执行。 */
@Composable
fun ConfirmSheet(title: String, body: String, confirmText: String,
                 onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppSheet(show = true, title = title, onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(body, fontSize = 14.sp, color = text2Color())
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    onClick = onDismiss)
                Spacer(Modifier.width(12.dp))
                TextButton(text = confirmText, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = { onDismiss(); onConfirm() })
            }
        }
    }
}

// ---------------- state holder ----------------

class AppData {
    var status by mutableStateOf<Json.Obj?>(null)
    var state by mutableStateOf<Json.Obj?>(null)
    var loading by mutableStateOf(true)
    var error by mutableStateOf("")
    var busy by mutableStateOf(false)
    var stateLoaded by mutableStateOf(false)
    // P0 状态源解耦：null=未检测，false=su 未授权（9090 API 只读降级），true=已授权
    var rootAuthorized by mutableStateOf<Boolean?>(null)
    var controllerError by mutableStateOf("")
    var groupNow by mutableStateOf<Map<String, String>>(emptyMap())
    var groupDelay by mutableStateOf<Map<String, Int>>(emptyMap())
    var allNodes by mutableStateOf<List<Json.Obj>>(emptyList())
    var modeOverride by mutableStateOf("")
    var existingTemplates by mutableStateOf<List<Json.Obj>>(emptyList())
    var templatesError by mutableStateOf("")
    var existingSubs by mutableStateOf<List<Json.Obj>>(emptyList())
    var providerInfo by mutableStateOf<Map<String, Pair<Int, String>>>(emptyMap())
    var groupMembers by mutableStateOf<Map<String, List<String>>>(emptyMap())
    var authUsers by mutableStateOf<List<Json.Obj>>(emptyList())
    var connUsers by mutableStateOf<Map<String, Json.Obj>>(emptyMap())
    var connCount by mutableIntStateOf(0)
    var connections by mutableStateOf<List<Json.Obj>>(emptyList())
    var closedConnections by mutableStateOf<List<Pair<Json.Obj, String>>>(emptyList())
    var inPortApplied by mutableStateOf(true)
    var memInuse by mutableStateOf(0.0)
    var uptimeText by mutableStateOf("")
    var groupTypes by mutableStateOf<Map<String, String>>(emptyMap())
    var upTotal by mutableStateOf(0.0)
    var downTotal by mutableStateOf(0.0)
    var version by mutableIntStateOf(0)
    var refreshGen = 0
    var mixedPort by mutableIntStateOf(7890)
    var delayStamp by mutableStateOf("")
    var lastApplyError by mutableStateOf("")
    /** 解析嵌套组到实际叶子节点（P0-2）。 */
    fun leafOf(name: String): String {
        var cur = name; val seen = mutableSetOf<String>()
        while (true) {
            val next = groupNow[cur] ?: return cur
            if (next.isEmpty() || next == cur || !seen.add(cur)) return cur
            cur = next
        }
    }
    fun delayOf(name: String): Int? = groupDelay[leafOf(name)] ?: groupDelay[name]
    // Staged config edits (v3.1.0): edits do NOT take effect in real
    // time. They accumulate in pendingState / pendingOps until the user
    // taps 应用生效 in the bottom bar; only then merge + hot reload +
    // re-read config. effState is what every page displays.
    var pendingState by mutableStateOf<Json.Obj?>(null)
    var pendingLabels by mutableStateOf<List<String>>(emptyList())
    val pendingOps = mutableListOf<Pair<String, () -> String>>()
    val pendingCount: Int get() = pendingLabels.size
    val effState: Json.Obj? get() = pendingState ?: state
    val addedSubs: List<Json.Obj> get() = effState?.a("subscriptions")?.objs() ?: emptyList()

    val rules: List<Json.Obj> get() = effState?.a("rules")?.objs() ?: emptyList()
    val users: List<Json.Obj> get() = effState?.a("users")?.objs() ?: emptyList()
    val groups: List<String> get() {
        val names = LinkedHashSet<String>()
        status?.a("groups")?.strs()?.let { names.addAll(it) }
        effState?.a("groups")?.objs()?.forEach { names.add(it.s("name")) }
        return names.filter { it.isNotEmpty() }
    }
    /** 总模式策略组: GLOBAL / name hints, else first non-panel group. */
    val mainGroup: String get() {
        val gs = groups
        if (gs.isEmpty()) return ""
        gs.firstOrNull { it == "总模式" }?.let { return it }
        gs.firstOrNull { it.equals("GLOBAL", true) }?.let { return it }
        val hints = listOf("总模式", "主选择", "模式选择", "节点选择", "代理选择", "总", "主")
        for (h in hints) gs.firstOrNull { it.contains(h) && !it.startsWith("SurfingWebUI-") }?.let { return it }
        return gs.firstOrNull { !it.startsWith("SurfingWebUI-") } ?: gs.first()
    }
    val running: Boolean get() = status?.b("running", false) ?: false
    val mode: String get() = modeOverride.ifEmpty { Store.currentMode(status) }
    val modeLabel: String get() = Store.modeLabel(mode)
}

private val mainHandler = Handler(Looper.getMainLooper())

fun runAsync(work: () -> String, done: (String?, String?) -> Unit) {
    Root.IO.execute {
        try {
            val msg = work()
            mainHandler.post { done(msg, null) }
        } catch (e: Throwable) {
            mainHandler.post { done(null, e.message ?: e.toString()) }
        }
    }
}

fun refreshAll(data: AppData, done: (String?) -> Unit = {}) {
    val gen = ++data.refreshGen
    if (data.status == null) data.loading = true
    Root.IO.execute {
        try {
            // P0 状态源解耦：先试 su 全量（status+state），失败不判未连接；
            // 9090 API 直读合成只读 status，su 只管 config 读写与脚本控制。
            var st: Json.Obj? = null
            var state = Json.Obj()
            var rootOk = false
            var suErr = ""
            try {
                st = Store.loadStatus(); state = Store.loadState(); rootOk = true
            } catch (e: Throwable) { suErr = e.message ?: e.toString() }
            if (st == null) {
                try {
                    val cfgApi = Root.api("GET", "/configs", null)
                    val syn = Json.Obj()
                    syn.put("running", true); syn.put("ok", true)
                    syn.put("mode", cfgApi.s("mode").ifEmpty { "rule" })
                    val mp = cfgApi.d("mixed-port", 7890.0).toInt()
                    syn.put("mixedPort", (if (mp > 0) mp else 7890).toString())
                    syn.put("groups", Json.Arr())
                    syn.put("config", Json.Obj())
                    st = syn
                } catch (e: Throwable) {
                    throw Exception(suErr.ifEmpty { e.message ?: e.toString() })
                }
            }
            val stF = st!!
            var templates = emptyList<Json.Obj>()
            var subs = emptyList<Json.Obj>()
            var auth = emptyList<Json.Obj>()
            var tplErr = ""
            var dataInPort = true
            try {
                if (!rootOk) throw Exception("未授予 root，只读模式：配置/订阅/规则需授权后读取")
                val cfgText = Store.loadConfigText()
                // Backfill secret/allow-lan from actual config so a later
                // save never clears values set outside the app state.
                for (line in cfgText.split("\n")) {
                    if (line.startsWith("secret:") && state.s("secret").isEmpty()) {
                        val v = line.substringAfter(":").trim().trim('"', '\'')
                        if (v.isNotEmpty()) state.put("secret", v)
                    }
                    if (line.startsWith("allow-lan:") && state.get("allowLan") == null) {
                        state.put("allowLan", line.substringAfter(":").trim() == "true")
                    }
                }
                dataInPort = cfgText.contains("IN-PORT," + (stF.s("mixedPort", "7890").ifEmpty { "7890" }))
                // 7891 三态对齐（豆姐 P0）：开关以实际 config
                // listeners/IN-PORT 回读为准，旧草稿缺字段时补齐，
                // 不再出现显示关但实际监听。
                val autoMatch = Regex("IN-PORT,(\\d+),SurfingWebUI-固定随机")
                    .findAll(cfgText).map { it.groupValues[1].toInt() }
                    .firstOrNull { it != (stF.s("mixedPort", "7890").toIntOrNull() ?: 7890) }
                state.put("autoPortEnabled", autoMatch != null)
                if (autoMatch != null) state.put("autoPort", autoMatch.toDouble())
                data.pendingState?.let { pend ->
                    if (pend.get("autoPortEnabled") == null) {
                        pend.put("autoPortEnabled", autoMatch != null)
                        if (autoMatch != null) pend.put("autoPort", autoMatch.toDouble())
                    }
                }
                templates = Logic.parseExistingTemplates(cfgText)
                subs = Logic.parseSubscriptions(cfgText)
                auth = Logic.parseAuthUsers(cfgText)
                // 账号防丢（豆姐P0）：state/旧草稿 users 为空但 config
                // authentication 还有账号时，从 config 回填（含 IN-USER
                // 目标与指定节点），下一次应用不再把账号冲掉。
                fun backfillUsers(st: Json.Obj?) {
                    if (st == null || auth.isEmpty()) return
                    if ((st.a("users")?.objs()?.size ?: 0) > 0) return
                    val arr = Json.Arr()
                    for (a in auth) {
                        val name = a.s("name")
                        val target = Regex("IN-USER," + Regex.escape(name) + ",([^\",]+)")
                            .find(cfgText)?.groupValues?.get(1)?.trim() ?: ""
                        val u = Json.Obj()
                        u.put("name", name); u.put("password", a.s("password"))
                        when {
                            target == "SurfingWebUI-轮流" -> {
                                u.put("mode", "round"); u.put("group", ""); u.put("action", "proxy") }
                            target.startsWith("SurfingWebUI-用户-") -> {
                                val node = Regex("name: \"" + Regex.escape(target) +
                                    "\"[\\s\\S]*?filter: \"\\(\\?i\\)\\^(.+?)\\\$\"")
                                    .find(cfgText)?.groupValues?.get(1)
                                    ?.replace("\\|", "|") ?: ""
                                u.put("mode", "node"); u.put("group", node); u.put("action", "proxy") }
                            target == "DIRECT" -> {
                                u.put("mode", "fixed"); u.put("group", ""); u.put("action", "direct") }
                            target == "REJECT" -> {
                                u.put("mode", "fixed"); u.put("group", ""); u.put("action", "reject") }
                            target.isEmpty() || target == "SurfingWebUI-固定随机" -> {
                                u.put("mode", "fixed"); u.put("group", ""); u.put("action", "proxy") }
                            else -> {
                                u.put("mode", "group"); u.put("group", target); u.put("action", "proxy") }
                        }
                        u.put("expiresAt", ""); u.put("note", "")
                        u.put("enabled", true); u.put("custom", true)
                        arr.add(u)
                    }
                    st.put("users", arr)
                }
                backfillUsers(state)
                backfillUsers(data.pendingState)
            } catch (e: Throwable) { tplErr = e.message ?: e.toString() }
            var now = emptyMap<String, String>()
            var types = emptyMap<String, String>()
            var memUse = 0.0; var upText = ""
            var delays = emptyMap<String, Int>()
            var members = emptyMap<String, List<String>>()
            var provInfo = emptyMap<String, Pair<Int, String>>()
            var connMap = emptyMap<String, Json.Obj>()
            var connList = emptyList<Json.Obj>()
            var allNodesList = emptyList<Json.Obj>()
            var connTotal = 0; var upT = 0.0; var downT = 0.0; var ctrlErr = ""
            try {
                val proxies = Root.api("GET", "/proxies", null).o("proxies")
                if (proxies != null) {
                    val m = mutableMapOf<String, String>()
                    val mem = mutableMapOf<String, List<String>>()
                    val dly = mutableMapOf<String, Int>()
                    val typ = mutableMapOf<String, String>()
                    for ((k, v) in proxies) {
                        if (v is Json.Obj) {
                            val n = v.s("now")
                            if (n.isNotEmpty()) m[k] = n
                            val all = v.a("all")?.strs()
                            if (!all.isNullOrEmpty()) mem[k] = all
                            val hist = v.a("history")?.objs()
                            val last = hist?.lastOrNull()?.d("delay", -1.0) ?: -1.0
                            if (last > 0) dly[k] = last.toInt()
                            val tp = v.s("type")
                            if (tp.isNotEmpty()) typ[k] = tp + if (v.b("udp", false)) " / udp" else ""
                        }
                    }
                    now = m; members = mem; delays = dly; types = typ
                    if ((stF.a("groups")?.strs()?.isEmpty() != false) && mem.isNotEmpty()) {
                        val ga = Json.Arr(); mem.keys.forEach { ga.add(it) }; stF.put("groups", ga)
                    }
                }
                val provs = Root.api("GET", "/providers/proxies", null).o("providers")
                if (provs != null) {
                    val pm = mutableMapOf<String, Pair<Int, String>>()
                    val nl = mutableListOf<Json.Obj>()
                    for ((k, v) in provs) {
                        if (v is Json.Obj) {
                            val list = v.a("proxies")?.objs() ?: emptyList()
                            pm[k] = list.size to v.s("updatedAt")
                            // Compatible providers are groups re-exported as
                            // providers; counting them inflates node total
                            // (402 vs real 101). Real nodes only from HTTP subs.
                            if (v.s("vehicleType") != "HTTP") continue
                            for (n in list) {
                                val o = Json.Obj()
                                o.put("name", n.s("name")); o.put("type", n.s("type"))
                                o.put("provider", k)
                                val hist = n.a("history")?.objs()
                                val last = hist?.lastOrNull()?.d("delay", -1.0) ?: -1.0
                                o.put("delay", if (last > 0) last else -1.0)
                                if (n.s("name").isNotEmpty()) nl.add(o)
                            }
                        }
                    }
                    provInfo = pm; allNodesList = nl
                }
                val connRoot = Root.api("GET", "/connections", null)
                upT = connRoot.d("uploadTotal", 0.0)
                downT = connRoot.d("downloadTotal", 0.0)
                val conns = connRoot.a("connections")?.objs()
                connTotal = conns?.size ?: 0
                connList = conns ?: emptyList()
                if (conns != null) {
                    val cm = mutableMapOf<String, Json.Obj>()
                    val ownIp = stF.s("lanIp", "")
                    for (c in conns) {
                        val md = c.o("metadata") ?: continue
                        var user = md.s("inboundUser")
                        if (user.isEmpty()) {
                            // LAN devices connect without auth (hotspot
                            // transparent or 7890 no password): inboundUser
                            // is empty, so key them by source IP or they
                            // never show up as users at all.
                            val src = md.s("sourceIP")
                            // Main user (phone itself, e.g. its LAN IP via
                            // transparent proxy) is NOT a user. Only
                            // unauthenticated 7890-inbound sources count.
                            val inboundPort = md.s("inboundPort")
                            if (inboundPort.isNotEmpty() && inboundPort != stF.s("mixedPort", "7890")) continue
                            if (src == ownIp || src.startsWith("127.") || src == "::1") continue
                            val priv = src.startsWith("192.168.") || src.startsWith("10.") ||
                                Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(src)
                            if (!priv) continue
                            user = "局域网设备 $src"
                        }
                        val agg = cm.getOrPut(user) {
                            Json.Obj().apply {
                                put("count", 0.0); put("up", 0.0); put("down", 0.0); put("node", "")
                            }
                        }
                        agg.put("count", agg.d("count", 0.0) + 1)
                        agg.put("up", agg.d("up", 0.0) + c.d("upload", 0.0))
                        agg.put("down", agg.d("down", 0.0) + c.d("download", 0.0))
                        val chains = c.a("chains")?.strs()
                        if (!chains.isNullOrEmpty()) agg.put("node", chains.first())
                    }
                    connMap = cm
                }
            } catch (e: Throwable) { ctrlErr = e.message ?: e.toString() }
            mainHandler.post {
                if (gen != data.refreshGen) return@post
                data.status = stF; data.state = state; data.groupNow = now
                data.mixedPort = stF.s("mixedPort", "7890").toIntOrNull() ?: 7890
                if (upText.isEmpty()) upText = stF.s("uptime", "")
                if (memUse == 0.0) memUse = st.d("memory", 0.0)
                data.groupDelay = delays; data.modeOverride = ""
                data.allNodes = allNodesList
                data.existingTemplates = templates; data.templatesError = tplErr
                data.existingSubs = subs; data.providerInfo = provInfo
                data.groupMembers = members; data.authUsers = auth
                data.connUsers = connMap; data.connCount = connTotal; data.connections = connList; data.inPortApplied = dataInPort
                data.upTotal = upT; data.downTotal = downT; data.memInuse = memUse; data.uptimeText = upText; data.groupTypes = types
                data.error = ""; data.controllerError = ctrlErr
                data.rootAuthorized = rootOk
                data.stateLoaded = rootOk; data.loading = false; data.version++
                try { Components.refreshAll(appCtx) } catch (e: Throwable) { }
                done(null)
            }
        } catch (e: Throwable) {
            mainHandler.post {
                if (gen != data.refreshGen) return@post
                data.loading = false
                data.rootAuthorized = false
                data.error = e.message ?: e.toString()
                // Safe mode: enter an empty usable UI instead of crashing
                // or dead-locking on null state (no root / module absent /
                // backend error must never take the whole app down).
                if (data.state == null) {
                    val empty = Json.Obj()
                    empty.put("rules", Json.Arr()); empty.put("users", Json.Arr())
                    data.state = empty
                }
                done(data.error)
            }
        }
    }
}

/** Stage a config edit: mutate a copy into pendingState only. Nothing
 *  touches the kernel/config until 应用生效 (applyPending). */
fun applyChange(data: AppData, success: String, mutate: (Json.Obj) -> String?, done: (String?, String?) -> Unit) {
    if (!data.stateLoaded) { done(null, "未授予 root 权限，已禁止保存以防覆盖。点首页「申请 root 授权」，或去 SukiSU「超级用户」列表开启本 App 后重试"); return }
    if (data.busy) { done(null, "正在应用，请稍候"); return }
    val cur = data.effState ?: run { done(null, "状态未加载，请先刷新状态"); return }
    val next = try { cur.deepCopy() } catch (e: Throwable) {
        done(null, "状态数据异常：${e.message ?: e}"); return
    }
    val err = try { mutate(next) } catch (e: Throwable) {
        done(null, "操作失败：${e.message ?: e}"); return
    }
    if (err != null && err.isNotEmpty()) { done(null, err); return }
    data.pendingState = next
    data.pendingLabels = data.pendingLabels + success
    saveDraft(data)
    done("已暂存：$success，点底部「应用生效」后生效", null)
}

/** Stage a non-state config op (existing subscription slot edit etc.). */
fun stageOp(data: AppData, label: String, op: () -> String) {
    data.pendingOps.add(label to op)
    data.pendingLabels = data.pendingLabels + label
    saveDraft(data)
}

/** 暂存草稿落盘：进程被杀后恢复 pendingState+标签（ops 无法序列化，
 *  恢复时明示需重新暂存那几项，不假装还在）。 */
fun saveDraft(data: AppData) {
    try {
        val prefs = appCtx.getSharedPreferences("surfing_draft", Context.MODE_PRIVATE)
        if (data.pendingCount == 0) { prefs.edit().clear().apply(); return }
        prefs.edit()
            .putString("state", data.pendingState?.let { Json.write(it) } ?: "")
            .putString("labels", data.pendingLabels.joinToString("\n"))
            .putInt("ops", data.pendingOps.size)
            .apply()
    } catch (e: Throwable) { /* draft is best-effort */ }
}

fun loadDraft(data: AppData): String {
    return try {
        val prefs = appCtx.getSharedPreferences("surfing_draft", Context.MODE_PRIVATE)
        val labels = prefs.getString("labels", "") ?: ""
        if (labels.isEmpty()) return ""
        val stateText = prefs.getString("state", "") ?: ""
        if (stateText.isNotEmpty()) data.pendingState = Json.parse(stateText) as? Json.Obj
        data.pendingLabels = labels.split("\n").filter { it.isNotEmpty() }
        val ops = prefs.getInt("ops", 0)
        if (ops > 0) "已恢复暂存草稿，其中 $ops 项操作需重新暂存后应用"
        else "已恢复暂存草稿，点底部「应用生效」生效"
    } catch (e: Throwable) { "" }
}

/** Immediate apply, only for runtime actions that are not config edits
 *  (hot reload of current state, one-time total-mode rule write). */
fun directApply(data: AppData, success: String, done: (String?, String?) -> Unit) {
    if (!data.stateLoaded) { done(null, "未授予 root 权限，热重载需要授权。点首页「申请 root 授权」，或去 SukiSU「超级用户」列表开启本 App 后重试"); return }
    if (data.busy) { done(null, "正在应用，请稍候"); return }
    val cur = data.effState ?: run { done(null, "状态未加载，请先刷新状态"); return }
    data.busy = true
    Root.IO.execute {
        try {
            Store.applyState(cur.deepCopy(), data.status)
            mainHandler.post {
                data.busy = false
                data.pendingState = null; data.pendingOps.clear(); data.pendingLabels = emptyList()
                saveDraft(data)
                refreshAll(data) { done(success, null) }
            }
        } catch (e: Throwable) {
            mainHandler.post { data.busy = false; done(null, e.message ?: e.toString()) }
        }
    }
}

/** 应用生效: write staged state + run staged ops, hot reload, then
 *  re-read config and refresh every page. Bottom提示「已生效」. */
fun applyPending(data: AppData, toast: (String) -> Unit) {
    if (data.busy || data.pendingCount == 0) return
    data.busy = true
    Root.IO.execute {
        val notes = mutableListOf<String>()
        var failure: String? = null
        // State first; clear it only after it really landed, so a later
        // op failure never re-applies state or fake-keeps it (P0-4).
        val staged = data.pendingState
        if (staged != null) {
            try {
                Store.applyState(staged, data.status)
                mainHandler.post { data.pendingState = null }
            } catch (e: Throwable) { failure = e.message ?: e.toString() }
        }
        if (failure == null) {
            // Ops run one by one; each success is removed immediately so
            // retry never re-executes a finished op.
            // Remove synchronously on this thread: posting the removal
            // let the loop re-run the same op and double-remove
            // (IndexOutOfBounds crash, v3.2.6 真机).
            while (data.pendingOps.isNotEmpty()) {
                val (label, op) = data.pendingOps.first()
                try {
                    notes.add(op())
                    data.pendingOps.removeAt(0)
                    mainHandler.post {
                        data.pendingLabels = data.pendingLabels - label
                        saveDraft(data)
                    }
                } catch (e: Throwable) { failure = e.message ?: e.toString(); break }
            }
        }
        mainHandler.post {
            data.busy = false
            if (failure == null) {
                data.lastApplyError = ""
                data.pendingLabels = emptyList(); saveDraft(data)
                refreshAll(data) {
                    toast("已生效，配置已重新读取" +
                        if (notes.isNotEmpty()) " · " + notes.joinToString("；") else "")
                }
            } else {
                data.lastApplyError = failure ?: ""
                saveDraft(data)
                toast("应用失败（已成功的不会重复，未成功的暂存保留）：$failure")
                refreshAll(data)
            }
        }
    }
}

fun discardPending(data: AppData, toast: (String) -> Unit) {
    data.lastApplyError = ""
    data.pendingState = null; data.pendingOps.clear(); data.pendingLabels = emptyList()
    saveDraft(data)
    refreshAll(data) { toast("已放弃暂存更改，配置已重新读取") }
}

// ---------------- root ----------------

@Composable
fun AppRoot(navRequest: Pair<String, Int>) {
    val data = remember { AppData() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var ruleSheet by remember { mutableStateOf<Int?>(null) } // -1 add, >=0 edit
    var userSheet by remember { mutableStateOf<Int?>(null) }
    var subSheet by remember { mutableStateOf<Int?>(null) } // -1 add, >=0 edit added
    var prefill by remember { mutableStateOf("") }
    var subPrefill by remember { mutableStateOf("") }
    var showRulesSheet by remember { mutableStateOf(false) }
    var showSubsSheet by remember { mutableStateOf(false) }
    var showNodesSheet by remember { mutableStateOf(false) }
    var showLogsSheet by remember { mutableStateOf(false) }
    // v3.2.0 首页一页：去底栏，用户/设置整页二级承接，模板/备份网格直达。
    var showUsersPage by remember { mutableStateOf(false) }
    var showSettingsPage by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var showAppFilterSheet by remember { mutableStateOf(false) }
    var showBackendPage by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }
    var confirmHotReloadBottom by remember { mutableStateOf(false) }
    var hotReloadBusy by remember { mutableStateOf(false) }
    var restartingBottom by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    fun toast(msg: String) { scope.launch { snackbar.showSnackbar(msg) } }
    val ctx = LocalContext.current
    // 后端面板在 App 内打开（v3.4.0 老大定版）：二级页内嵌 WebView
    // 加载内核 external-ui（Zash），不跳转外部浏览器。
    fun openBackendPanel() {
        if (!data.running) {
            toast("内核未运行，后端面板打不开。点首页左上角开关启动服务" +
                if (data.controllerError.isNotEmpty()) "（${data.controllerError}）" else "")
            return
        }
        showBackendPage = true
    }

    // v3.6.2 老大定版：热重载全局右上角常驻（首页/二级页都在，
    // 弹窗打开时被弹窗盖住不抢层级），逻辑与原首页按钮一致。
    fun requestHotReload() {
        if (data.rootAuthorized == false) {
            toast("未授予 root 权限，热重载需要授权。点首页「申请 root 授权」，或去 SukiSU「超级用户」列表开启本 App")
            return
        }
        if (hotReloadBusy) return
        hotReloadBusy = true
        if (data.pendingCount > 0) confirmHotReloadBottom = true
        else directApply(data, "已热重载，配置已重新读取") { ok, err -> toast(ok ?: err ?: "") }
    }
    LaunchedEffect(hotReloadBusy) {
        if (hotReloadBusy) { delay(4000); hotReloadBusy = false }
    }

    fun apply(success: String, mutate: (Json.Obj) -> String?) {
        applyChange(data, success, mutate) { ok, err -> toast(ok ?: err ?: "") }
    }

    LaunchedEffect(Unit) {
        refreshAll(data) { err ->
            if (err != null) toast(err)
            else if (!data.inPortApplied && data.stateLoaded) {
                // One-time: write total-mode IN-PORT rule so LAN/7890 users
                // actually take effect without manual re-save.
                directApply(data, "用户总模式已生效") { ok, e2 ->
                    if (ok != null) toast(ok)
                }
            }
        }
        val draftNote = loadDraft(data)
        if (draftNote.isNotEmpty()) toast(draftNote)
    }
    // page 路由 / 深链真达（P0-1/2）：nodes→全部节点，subs_add→添加订阅，
    // install-config→订阅导入预填（不再塞给加规则）。
    LaunchedEffect(navRequest.second) {
        val req = navRequest.first
        when {
            req == "page:home" -> {
                showNodesSheet = false; showUsersPage = false
                showSettingsPage = false; showLogsSheet = false
                showTemplatesSheet = false; showBackupSheet = false
                showSubsSheet = false; showRulesSheet = false
                showAppFilterSheet = false; showBackendPage = false
                ruleSheet = null; userSheet = null; subSheet = null
            }
            req == "page:nodes" -> showNodesSheet = true
            req == "page:users" -> showUsersPage = true
            req == "page:settings" -> showSettingsPage = true
            req == "page:logs" -> showLogsSheet = true
            req == "page:templates" -> showTemplatesSheet = true
            req == "page:backup" -> showBackupSheet = true
            req == "page:subs" -> showSubsSheet = true
            req == "page:rules" -> showRulesSheet = true
            req == "page:subs_add" -> { showSubsSheet = true; subSheet = -1 }
            req.startsWith("deeplink:") -> {
                subPrefill = req.removePrefix("deeplink:")
                showSubsSheet = true; subSheet = -1
            }
        }
    }

    // 返回逻辑定版：弹窗先关弹窗；二级回首页；首页无二级/弹窗时
    // 第一次提示、2秒内第二次才退出。显式接管，不靠弹窗组件自理。
    var lastHomeBack by remember { mutableStateOf(0L) }
    BackHandler {
        when {
            confirmDiscard -> confirmDiscard = false
            confirmRestart -> confirmRestart = false
            confirmHotReloadBottom -> confirmHotReloadBottom = false
            ruleSheet != null -> ruleSheet = null
            userSheet != null -> userSheet = null
            subSheet != null -> { subSheet = null; subPrefill = "" }
            showLogsSheet -> showLogsSheet = false
            showTemplatesSheet -> showTemplatesSheet = false
            showBackupSheet -> showBackupSheet = false
            showAppFilterSheet -> showAppFilterSheet = false
            showBackendPage -> showBackendPage = false
            showNodesSheet -> showNodesSheet = false
            showSubsSheet -> showSubsSheet = false
            showRulesSheet -> showRulesSheet = false
            showSettingsPage -> showSettingsPage = false
            showUsersPage -> showUsersPage = false
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastHomeBack < 2000) {
                    (ctx as? ComponentActivity)?.finish()
                } else {
                    lastHomeBack = now
                    toast("再按一次返回退出软件")
                }
            }
        }
    }
    Scaffold(
        bottomBar = {
            Column {
                if (data.pendingCount > 0) {
                    Card(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                if (data.lastApplyError.isNotEmpty()) {
                                    Text("应用失败，暂存已保留", fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold, color = badColor())
                                    Text(data.lastApplyError, fontSize = 12.sp,
                                        color = text2Color(), maxLines = 2,
                                        overflow = TextOverflow.Ellipsis)
                                    Box(Modifier.padding(top = 4.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                        .background(badColor().copy(alpha = 0.10f))
                                        .clickable { showLogsSheet = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text("看校验日志", fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold, color = badColor())
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                                Text("有 ${data.pendingCount} 项配置待应用",
                                    style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold)
                                Text(data.pendingLabels.takeLast(2).joinToString("；") +
                                    if (data.pendingCount > 2) " 等" else "",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant)
                            }
                            // 自绘按钮：Miuix TextButton 在 bottomBar 里点按无响应（v3.2.6 真机实测），改 clickable Box
                            Box(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .background(secondaryBg())
                                .clickable(enabled = !data.busy) { confirmDiscard = true }
                                .padding(horizontal = 18.dp, vertical = 12.dp)) {
                                Text("放弃", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .background(accentColor())
                                .clickable(enabled = !data.busy) {
                                    toast("正在应用…"); applyPending(data, ::toast)
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp)) {
                                Text(if (data.busy) "应用中…" else "应用生效",
                                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(state = snackbar) },
    ) { padding ->
        // Sheets MUST be composed inside Scaffold: Miuix SuperBottomSheet
        // renders through Scaffold's MiuixPopupHost. Composing them outside
        // (v3.0.0 bug) made the FAB appear to do nothing.
        Box(Modifier.fillMaxSize()) {
            // 定版：节点/用户/订阅/规则/设置整页推入；代理=近全高弹窗。
            // v3.4.0 二级页面过渡动画：推入右滑+淡入，返回反向。
            val pageKey = when {
                showBackendPage -> "backend"
                showAppFilterSheet -> "appfilter"
                showUsersPage -> "users"
                showSettingsPage -> "settings"
                showRulesSheet -> "rules"
                showSubsSheet -> "subs"
                showNodesSheet -> "nodes"
                else -> "home"
            }
            Box(Modifier.fillMaxSize().padding(top = 58.dp)) {
            AnimatedContent(targetState = pageKey, label = "page",
                transitionSpec = {
                    if (targetState == "home")
                        (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 4 } +
                            fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } +
                                fadeOut(tween(200)))
                    else
                        (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } +
                            fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 4 } +
                                fadeOut(tween(200)))
                }) { key ->
            when (key) {
                "backend" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                    BackendPanelPage { showBackendPage = false }
                }
                "appfilter" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                    AppFilterPage(data, ::toast) { showAppFilterSheet = false }
                }
                "users" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) { UsersPage(data, padding, ::toast, ::apply,
                    onAdd = { userSheet = -1 },
                    onEdit = { userSheet = it },
                    onBack = { showUsersPage = false }) }
                "settings" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) { SettingsPage(data, padding, ::toast, ::apply,
                    onBack = { showSettingsPage = false }) }
                "rules" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) { SecondaryPage("规则",
                    onBack = { showRulesSheet = false },
                    bottomAddText = "+ 添加规则",
                    onBottomAdd = { prefill = ""; ruleSheet = -1 }) {
                    RulesContent(data, ::toast, ::apply,
                        onAdd = { prefill = ""; ruleSheet = -1 },
                        onEdit = { ruleSheet = it })
                } }
                "subs" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) { SecondaryPage("订阅",
                    onBack = { showSubsSheet = false },
                    bottomAddText = "+ 添加订阅",
                    onBottomAdd = { subSheet = -1 }) {
                    SubscriptionsContent(data, ::toast, ::apply,
                        onAdd = { subSheet = -1 },
                        onEditAdded = { subSheet = it })
                } }
                "nodes" -> Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) { AllNodesPage(data, ::toast) { showNodesSheet = false } }
                else -> HomePage(data, padding, ::toast, ::apply,
                    onAddRule = { prefill = ""; ruleSheet = -1 },
                    onEditRule = { ruleSheet = it },
                    onShowRules = { showRulesSheet = true },
                    onShowSubs = { showSubsSheet = true },
                    onShowBackend = { openBackendPanel() },
                    onShowNodes = { showNodesSheet = true },
                    onShowLogs = { showLogsSheet = true },
                    onShowUsers = { showUsersPage = true },
                    onShowSettings = { showSettingsPage = true },
                    onShowTemplates = { showTemplatesSheet = true },
                    onShowBackup = { showBackupSheet = true },
                    onShowAppFilter = { showAppFilterSheet = true },
                    onRestart = {
                        if (data.rootAuthorized == false)
                            toast("未授予 root 权限，重启服务需要授权。点首页「申请 root 授权」，或去 SukiSU「超级用户」列表开启本 App")
                        else confirmRestart = true
                    })
            }
            }
            }
            // 全局顶栏：热重载固定右上角，内容在其下方滚动不被遮挡
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().height(58.dp)
                .padding(start = 18.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Surfing", fontSize = 21.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                Box(Modifier.clip(CircleShape).background(accentSoft())
                    .padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text("0.9.1beta", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        color = accentColor(), maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                GlobalHotReloadButton(busy = hotReloadBusy) { requestHotReload() }
            }
            if (confirmDiscard) ConfirmSheet("放弃暂存",
                "放弃 ${data.pendingCount} 项暂存更改？已生效的配置不受影响，放弃后无法恢复。",
                "放弃暂存", onDismiss = { confirmDiscard = false }) {
                discardPending(data, ::toast)
            }
            if (showLogsSheet) LogsSheet(data, ::toast) { showLogsSheet = false }
            if (showTemplatesSheet) TemplatesSheet(data, ::apply) { showTemplatesSheet = false }
            if (showBackupSheet) BackupSheet(data, ::toast) { showBackupSheet = false }
            if (confirmRestart) ConfirmSheet("重启服务", "重启内核服务，连接会短暂中断。", "重启",
                onDismiss = { confirmRestart = false }) {
                restartingBottom = true
                runAsync({ Store.restartService() }) { ok, err ->
                    restartingBottom = false; toast(ok ?: err ?: ""); refreshAll(data)
                }
            }
            if (confirmHotReloadBottom) ConfirmSheet("有暂存未应用",
                "热重载会丢弃 ${data.pendingCount} 项暂存更改。保留暂存请取消，先点底部「应用生效」。",
                "丢弃暂存并热重载", onDismiss = { confirmHotReloadBottom = false }) {
                discardPending(data) { }
                directApply(data, "已热重载，配置已重新读取") { ok, err -> toast(ok ?: err ?: "") }
            }
            val rs = ruleSheet
            if (rs != null) {
                RuleSheet(data, rs, prefill, ::toast, onDismiss = { ruleSheet = null }) { success, mutate ->
                    applyChange(data, success, mutate) { ok, err ->
                        toast(ok ?: err ?: ""); if (ok != null) ruleSheet = null
                    }
                }
            }
            val us = userSheet
            if (us != null) {
                UserSheet(data, us, ::toast, onDismiss = { userSheet = null }) { success, mutate ->
                    applyChange(data, success, mutate) { ok, err ->
                        toast(ok ?: err ?: ""); if (ok != null) userSheet = null
                    }
                }
            }
            val ss = subSheet
            if (ss != null) {
                AddedSubSheet(data, ss, ::toast, initialUrl = subPrefill, onDismiss = { subSheet = null; subPrefill = "" }) { success, mutate ->
                    applyChange(data, success, mutate) { ok, err ->
                        toast(ok ?: err ?: ""); if (ok != null) subSheet = null
                    }
                }
            }
        }
    }
}

@Composable
fun PageScaffold(title: String, padding: PaddingValues,
                 onBack: (() -> Unit)? = null,
                 content: @Composable (PaddingValues) -> Unit) {
    // 整页兜底与弹窗同标题语言：拖拽条意象+居中16sp粗标题+左返回
    Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 8.dp).width(36.dp).height(4.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.18f)))
        }
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (onBack != null) IconButton(onClick = onBack) {
                    Icon(MiuixIcons.Back, contentDescription = "返回首页")
                }
            }
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f), maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.width(44.dp))
        }
        Box(Modifier.fillMaxSize()) { content(PaddingValues(0.dp)) }
    }
}

@Composable
fun StatusLine(data: AppData) {
    val color = if (data.running) okColor() else MiuixTheme.colorScheme.onBackgroundVariant
    Row(
        Modifier.padding(horizontal = 28.dp).padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(
            text = when {
                data.loading && data.status == null -> "正在读取状态…"
                data.error.isNotEmpty() -> "未连接：${data.error}"
                data.running -> "运行中 · " + when (data.mode) { "global" -> "全局代理"; "direct" -> "全局直连"; else -> "规则模式 · 分流生效" }
                else -> "服务未运行 · ${data.modeLabel}模式"
            },
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.78f),
        )
    }
}

@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, summary: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp),
            tint = MiuixTheme.colorScheme.onBackgroundVariant)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(summary, style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant)
        Spacer(Modifier.height(20.dp))
        TextButton(text = action, onClick = onAction,
            colors = ButtonDefaults.textButtonColorsPrimary())
    }
}

/** 规则 / 全局 / 直连三选：PATCH 控制器直切 + 回读确认后才回显，
 *  切换中禁用防连点。首页与设置共用。 */
@Composable
fun ModeTabRow(data: AppData, toast: (String) -> Unit, inset: Boolean = false) {
    var switching by remember { mutableStateOf(false) }
    val mode = data.mode
    val idx = when (mode) { "global" -> 1; "direct" -> 2; else -> 0 }
    Column {
        // Custom segmented control (v3.1.9): Miuix TabRow clipped its
        // left pill and read flat; soft track + raised white pill.
        val labels = listOf("规则", "全局", "直连")
        Row(
            Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(if (inset) surface2Color()
                    else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.055f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            labels.forEachIndexed { i, label ->
                val selected = i == idx
                val pillBg by animateColorAsState(
                    if (selected && inset) accentColor()
                    else if (selected) MiuixTheme.colorScheme.surface else Color.Transparent,
                    tween(220, easing = FastOutSlowInEasing), label = "pill")
                val pillFg by animateColorAsState(
                    if (selected && inset) Color.White
                    else if (selected) MiuixTheme.colorScheme.primary
                    else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    tween(220, easing = FastOutSlowInEasing), label = "pillFg")
                Box(
                    Modifier.weight(1f)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .then(if (selected) Modifier.border(1.dp,
                            MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                            androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            else Modifier)
                        .clickable(enabled = !switching) {
                            val m = listOf("rule", "global", "direct")[i]
                            if (m != mode && !switching) {
                                switching = true
                                runAsync({ Store.setMode(m) }) { ok, err ->
                                    switching = false
                                    if (err != null) toast(err)
                                    else {
                                        data.modeOverride = m
                                        toast((ok ?: "模式已切换") + "，点下方提示条可回规则模式")
                                        refreshAll(data)
                                    }
                                }
                            }
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontSize = 14.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = pillFg)
                }
            }
        }
        AnimatedVisibility(switching, enter = fadeIn(tween(200)) + expandVertically(tween(240)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(200))) {
            Text("正在切换模式…", style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.padding(top = 8.dp))
        }
        // 切全局/直连提示条 + 一键回规则（P0-11 防误触，可撤销）
        if (mode == "global" || mode == "direct") {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .background(warnColor().copy(alpha = 0.13f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (mode == "global") "全局代理中，分流规则不生效"
                     else "全局直连中，全部不走代理",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
                TextButton(text = "回规则模式", enabled = !switching, onClick = {
                    switching = true
                    runAsync({ Store.setMode("rule") }) { ok, err ->
                        switching = false
                        if (err != null) toast(err)
                        else { data.modeOverride = "rule"; toast("已回规则模式"); refreshAll(data) }
                    }
                })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
/** 服务运行中三按钮统一 UI（开关/重启/后端）：同高、同圆角、同图标+文字。 */
@Composable
fun ServiceActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    sub: String,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    // Soft tinted buttons (v3.1.9): each action owns a pastel wash so
    // the row reads as three real buttons, not floating icons.
    val accent = if (tint == Color.Unspecified) MiuixTheme.colorScheme.primary else tint
    val bg = accent.copy(alpha = if (active) 0.16f else 0.10f)
    Column(
        modifier.heightIn(min = 64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, modifier = Modifier.size(21.dp),
            tint = if (enabled) accent else MiuixTheme.colorScheme.onBackgroundVariant)
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            color = if (enabled) accent else MiuixTheme.colorScheme.onBackgroundVariant)
        if (sub.isNotEmpty()) Text(sub, fontSize = 11.5.sp, fontWeight = FontWeight.Medium,
            color = text2Color(), maxLines = 1)
    }
}


@Composable
fun OverviewTile(title: String, summary: String,
                 icon: androidx.compose.ui.graphics.vector.ImageVector,
                 modifier: Modifier = Modifier,
                 tint: Color = Color.Unspecified,
                 onClick: () -> Unit) {
    val accent = if (tint == Color.Unspecified) MiuixTheme.colorScheme.primary else tint
    Column(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        .background(MiuixTheme.colorScheme.surface)
        .border(1.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.055f),
            androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 13.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, modifier = Modifier.size(15.dp), tint = accent)
            }
            Spacer(Modifier.width(9.dp))
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Text(summary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.62f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun EntryDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 62.dp, end = 18.dp).height(1.dp)
        .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f)))
}

/** 首页入口一行一列表（老大定版）：图标+标题+副字+箭头。 */
@Composable
fun EntryTile(title: String, summary: String,
              icon: androidx.compose.ui.graphics.vector.ImageVector,
              modifier: Modifier = Modifier,
              onClick: () -> Unit) {
    val tileSrc = remember { MutableInteractionSource() }
    val tilePressed by tileSrc.collectIsPressedAsState()
    val tileScale by animateFloatAsState(if (tilePressed) 0.98f else 1f,
        spring(dampingRatio = 0.6f, stiffness = 500f), label = "tile")
    Row(modifier.fillMaxWidth().scale(tileScale)
        .clickable(interactionSource = tileSrc, indication = null, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(accentSoft()), contentAlignment = Alignment.Center) {
            Icon(icon, title, modifier = Modifier.size(20.dp), tint = accentColor())
        }
        Spacer(Modifier.width(13.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f))
        Text(summary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.52f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp))
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 16.sp, fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.40f))
    }
}

// ---------------- home page ----------------
// v3.1.8 恢复我们 v3.1.6 前首页布局（服务运行中大卡/延迟/模式/
// 总模式/全部节点/概览），不照抄原版 hero。紧凑排版+显示效果：
// 状态只在大卡显示一次（去掉顶部重复状态行），字级对比拉开、
// 副文字加深加粗、间距收紧，一屏看全不被底栏压。


/** 首页紧凑导航行（总模式/全部节点）：图标+标题+副字+箭头。 */
@Composable
fun HomeNavRow(icon: androidx.compose.ui.graphics.vector.ImageVector,
               title: String, summary: String,
               tint: Color = Color.Unspecified,
               onClick: () -> Unit) {
    val accent = if (tint == Color.Unspecified) MiuixTheme.colorScheme.primary else tint
    Row(Modifier.fillMaxWidth()
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 2.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, modifier = Modifier.size(20.dp), tint = accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(summary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                maxLines = 2)
        }
        Box(Modifier.size(20.dp).clip(CircleShape)
            .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center) {
            Text("›", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.45f))
        }
    }
}

/** provider updatedAt(ISO 带时区) 转本地时区显示。 */
fun formatUpdatedAt(iso: String): String = try {
    val odt = java.time.OffsetDateTime.parse(iso)
    odt.atZoneSameInstant(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
} catch (e: Throwable) { iso.take(16).replace("T", " ") }


/** 首页模块标题（v3.4.0 四大模块）：序号小标+标题+副字。 */
@Composable
fun HomeModuleTitle(no: String, title: String, sub: String) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(15.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
            .background(accentColor()))
        Spacer(Modifier.width(8.dp))
        Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onBackground)
        Spacer(Modifier.width(8.dp))
        Text(sub, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = text2Color(),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
/** 首页模块入场：错峰上浮淡入。 */
@Composable
fun HomeModule(index: Int, content: @Composable ColumnScope.() -> Unit) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(index * 70L); entered = true }
    val a by animateFloatAsState(if (entered) 1f else 0f, tween(320), label = "modA")
    val dy by animateFloatAsState(if (entered) 0f else 22f,
        spring(dampingRatio = 0.82f, stiffness = 300f), label = "modDy")
    Column(Modifier.padding(horizontal = 12.dp)
        .graphicsLayer { alpha = a; translationY = dy }, content = content)
}
/** 全局右上角热重载胶囊（v3.6.2）：图标+文字，忙碌转圈防连点。 */
@Composable
fun GlobalHotReloadButton(busy: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 520f), label = "globalReloadS")
    val rot = rememberInfiniteTransition(label = "globalReloadSpin")
    val angle by rot.animateFloat(0f, 360f,
        infiniteRepeatable(tween(900, easing = LinearEasing)), label = "globalReloadA")
    Row(Modifier.height(38.dp).scale(scale).clip(CircleShape)
        .background(groupCardColor())
        .border(1.dp, MiuixTheme.colorScheme.onBackground.copy(alpha = 0.07f), CircleShape)
        .clickable(interactionSource = src, indication = null, enabled = !busy, onClick = onClick)
        .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(MiuixIcons.Update, contentDescription = "热重载",
            modifier = Modifier.size(18.dp).graphicsLayer { if (busy) rotationZ = angle },
            tint = accentColor())
        Spacer(Modifier.width(5.dp))
        Text(if (busy) "重载中" else "热重载", fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold, color = accentColor(), maxLines = 1)
    }
}

/** 顶部小图标按钮（重启）：按压缩放+忙碌转圈。 */
@Composable
fun TopIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String,
                  busy: Boolean = false, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 520f), label = "topBtn")
    val rot = rememberInfiniteTransition(label = "spin")
    val angle by rot.animateFloat(0f, 360f,
        infiniteRepeatable(tween(900, easing = LinearEasing)), label = "spinA")
    Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(36.dp).scale(scale).clip(CircleShape)
            .background(groupCardColor())
            .clickable(interactionSource = src, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc,
                modifier = Modifier.size(19.dp)
                    .graphicsLayer { if (busy) rotationZ = angle },
                tint = if (busy) accentColor()
                    else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.78f))
        }
        Spacer(Modifier.height(2.dp))
        Text(desc, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = text2Color())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePage(
    data: AppData, padding: PaddingValues,
    toast: (String) -> Unit,
    apply: (String, (Json.Obj) -> String?) -> Unit,
    onAddRule: () -> Unit,
    onEditRule: (Int) -> Unit,
    onShowRules: () -> Unit,
    onShowSubs: () -> Unit,
    onShowBackend: () -> Unit,
    onShowNodes: () -> Unit = {},
    onShowLogs: () -> Unit = {},
    onShowUsers: () -> Unit = {},
    onShowSettings: () -> Unit = {},
    onShowTemplates: () -> Unit = {},
    onShowBackup: () -> Unit = {},
    onShowAppFilter: () -> Unit = {},
    onRestart: () -> Unit = {},
) {
    val homeCtx = LocalContext.current
    var showMainGroup by remember { mutableStateOf(false) }
    var showConns by remember { mutableStateOf(false) }
    BackHandler(enabled = showMainGroup || showConns) {
        if (showMainGroup) showMainGroup = false else showConns = false
    }
    var restarting by remember { mutableStateOf(false) }
    var latencies by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var latencyFailed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var testing by remember { mutableStateOf(false) }
    var optimizing by remember { mutableStateOf(false) }
    var optimizeMsg by remember { mutableStateOf("") }
    var egress by remember { mutableStateOf("") }
    var upRate by remember { mutableStateOf(0.0) }
    // 已运行走字：以回读文本为基数每秒递增，不再停在旧秒数（豆姐P1）
    var uptimeTick by remember { mutableStateOf(0L) }
    LaunchedEffect(data.uptimeText) {
        uptimeTick = 0L
        while (true) { delay(1000); uptimeTick++ }
    }
    fun uptimeShown(): String {
        val t = data.uptimeText
        fun num(unit: String) = Regex("(\\d+)\\s*" + unit).find(t)
            ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        var sec = num("天") * 86400 + num("小时") * 3600 +
            num("分钟") * 60 + num("分") * 60 + num("秒") + uptimeTick
        if (sec <= 0L) return t
        val d = sec / 86400; sec %= 86400
        val h = sec / 3600; sec %= 3600
        val m = sec / 60; val ss = sec % 60
        return when {
            d > 0 -> "${d}d ${h}h ${m}m"
            h > 0 -> "${h}h ${m}m ${ss}s"
            m > 0 -> "${m}m ${ss}s"
            else -> "${ss}s"
        }
    }
    var downRate by remember { mutableStateOf(0.0) }
    val latencyTargets = listOf(
        "Huawei" to "https://connectivitycheck.platform.hicloud.com/generate_204",
        "Cloudflare" to "https://cp.cloudflare.com/generate_204",
        "Google" to "https://www.gstatic.com/generate_204",
    )
    fun runLatency(manual: Boolean = false) {
        if (testing) return
        if (!data.running || data.mainGroup.isEmpty()) {
            if (!manual) return
            toast("服务未运行，延迟测不了。点顶部「启动」按钮启动服务"); return
        }
        testing = true
        val group = data.mainGroup
        runAsync({
            val out = mutableMapOf<String, Int>()
            val failed = mutableSetOf<String>()
            for ((name, url) in latencyTargets) {
                val via = if (name == "Huawei") "DIRECT" else group
                try { out[name] = Store.speedTestUrl(via, url) }
                catch (e: Throwable) { failed.add(name) }
            }
            val ip = try { Store.egressIpRegion() } catch (e: Throwable) { "" }
            (out.entries.joinToString(",") { "${it.key}=${it.value}" } +
                "|" + failed.joinToString(",") + "|" + ip)
        }) { ok, err ->
            testing = false
            if (err == null && ok != null) {
                val parts = ok.split("|")
                latencies = parts.getOrNull(0)?.split(",")?.mapNotNull {
                    val kv = it.split("="); if (kv.size == 2) kv[0] to (kv[1].toIntOrNull() ?: -1) else null
                }?.toMap() ?: emptyMap()
                latencyFailed = parts.getOrNull(1)?.split(",")?.filter { it.isNotEmpty() }?.toSet()
                    ?: emptySet()
                egress = parts.getOrNull(2) ?: ""
                data.delayStamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.CHINA).format(java.util.Date())
            }
        }
    }
    fun runOptimizeNode() {
        if (optimizing) return
        if (!data.running || data.mainGroup.isEmpty()) {
            toast("服务未运行，优选不了。先启动服务"); return
        }
        optimizing = true; optimizeMsg = "正在测当前组…"
        runAsync({ Store.optimizeCurrentGroup(data.mainGroup) }) { ok, err ->
            optimizing = false
            if (err != null) { optimizeMsg = ""; toast(err) }
            else {
                val r = try { Json.parseObj(ok ?: "{}") } catch (e: Throwable) { Json.Obj() }
                val delays = r.o("delays")?.entries?.mapNotNull { (k, v) ->
                    (v as? Number)?.let { k to it.toInt() }
                }?.toMap() ?: emptyMap()
                if (delays.isNotEmpty()) data.groupDelay = data.groupDelay + delays
                optimizeMsg = r.s("msg").ifEmpty { "已优选节点" }
                toast(optimizeMsg)
                refreshAll(data); runLatency(true)
            }
        }
    }
    LaunchedEffect(data.mainGroup, data.running) {
        runLatency()
        // 选中组叶子延迟自动测（P0-2），不让 chip 长期假未测速
        if (data.running && data.mainGroup.isNotEmpty()) {
            val g = data.mainGroup
            runAsync({ Store.groupDelayTest(g) }) { ok, _ ->
                val r = try { Json.parseObj(ok ?: "{}") } catch (e: Throwable) { Json.Obj() }
                val map = r.entries.mapNotNull { (k, v) ->
                    (v as? Number)?.let { k to it.toInt() }
                }.toMap()
                if (map.isNotEmpty()) data.groupDelay = data.groupDelay + map
            }
        }
    }
    // 首页自动刷新（30 秒），不可见时 Pager 仍组合但开销低
    LaunchedEffect(Unit) { while (true) { delay(30000); refreshAll(data) } }
    // 实时速率前台 1 秒轮询（P1），离开首页组合即停
    LaunchedEffect(data.running) {
        var prevUp = -1.0; var prevDown = -1.0
        while (data.running) {
            delay(1000)
            runAsync({
                val r = Root.api("GET", "/connections", null)
                r.d("uploadTotal", 0.0).toString() + "|" + r.d("downloadTotal", 0.0).toString()
            }) { ok, _ ->
                val parts = ok?.split("|")
                val up = parts?.getOrNull(0)?.toDoubleOrNull()
                val down = parts?.getOrNull(1)?.toDoubleOrNull()
                if (up != null && down != null) {
                    if (prevUp >= 0) {
                        upRate = (up - prevUp).coerceAtLeast(0.0)
                        downRate = (down - prevDown).coerceAtLeast(0.0)
                    }
                    prevUp = up; prevDown = down
                    data.upTotal = up; data.downTotal = down
                }
            }
        }
    }
    var busy by remember { mutableStateOf(false) }
    val userCount = (data.authUsers.map { it.s("name") } +
        data.users.map { it.s("name") } + data.connUsers.keys).toSet().size
    val st = data.status
    val cfg = st?.o("config")
    val green = okColor()

    var homeIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { homeIn = true }
    val homeAlpha by animateFloatAsState(if (homeIn) 1f else 0f, tween(300), label = "homeA")
    val homeDy by animateFloatAsState(if (homeIn) 0f else 26f,
        spring(dampingRatio = 0.85f, stiffness = 260f), label = "homeDy")
    Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())
        .graphicsLayer { alpha = homeAlpha; translationY = homeDy }) {
        // v3.4.1 首页三大模块：①核心控制 ②网络延迟 ③功能列表（工具维护并入）
        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                HomeModule(0) {
                    HomeModuleTitle("01", "核心控制", "服务 · 策略 · 模式")
                    Card(Modifier.fillMaxWidth()) {
                        // v3.6.2 服务块整体重排：热重载移全局右上角后，
                        // 状态/开关重启/总模式/代理模式合并单面板铺满，
                        // 右侧用模式胶囊+速率+信息胶囊填实，不留空位。
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            var pillBusy by remember { mutableStateOf("") }
                            Column(Modifier.fillMaxWidth()) {
                            // vc53 按审美重做：状态行 + 一体化分段控制台。
                            // 开关占主段（渐变+动态弧），重启是同一容器右段，
                            // 不再是贴角小角标；一二模块整体压紧。
                            val pulse = rememberInfiniteTransition(label = "pulse")
                            val halo by pulse.animateFloat(0.45f, 1f,
                                infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing),
                                    RepeatMode.Reverse), label = "halo")
                            val arcAngle by pulse.animateFloat(0f, 360f,
                                infiniteRepeatable(tween(2400, easing = LinearEasing)),
                                label = "arc")
                            val powerTop by animateColorAsState(
                                if (data.running) Color(0xFF22C55E) else Color(0xFF98A2B3),
                                tween(320), label = "powerTop")
                            val powerBottom by animateColorAsState(
                                if (data.running) Color(0xFF0B8A43) else Color(0xFF667085),
                                tween(320), label = "powerBottom")
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(9.dp).clip(CircleShape)
                                    .background((if (data.running) green else offColor())
                                        .copy(alpha = if (data.running) halo else 0.75f)))
                                Spacer(Modifier.width(8.dp))
                                Text(when {
                                        busy -> "处理中…"
                                        data.loading && st == null -> "正在读取状态"
                                        data.error.isNotEmpty() -> "服务未连接"
                                        data.running -> "服务运行中"
                                        else -> "服务未运行"
                                    }, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 1, modifier = Modifier.weight(1f))
                                if (st != null) Box(Modifier.clip(CircleShape)
                                    .background(if (data.running) okColor().copy(alpha = 0.12f)
                                        else surface2Color())
                                    .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                    Text("${data.modeLabel}模式", fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (data.running) okColor() else text2Color(),
                                        maxLines = 1)
                                }
                            }
                            Spacer(Modifier.height(1.dp))
                            Text("端口 ${data.mixedPort} · 连接 ${data.connCount} 条" +
                                if (data.running && uptimeShown().isNotEmpty())
                                    " · 已运行 ${uptimeShown()}" else "",
                                fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                                color = text2Color(), maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 17.dp))
                            Spacer(Modifier.height(8.dp))
                            val powerSrc = remember { MutableInteractionSource() }
                            val powerPressed by powerSrc.collectIsPressedAsState()
                            val powerScale by animateFloatAsState(
                                if (powerPressed) 0.985f else 1f,
                                spring(dampingRatio = 0.55f, stiffness = 520f), label = "powerS")
                            val restartSrc = remember { MutableInteractionSource() }
                            val restartPressed by restartSrc.collectIsPressedAsState()
                            val restartScale by animateFloatAsState(
                                if (restartPressed) 0.96f else 1f,
                                spring(dampingRatio = 0.55f, stiffness = 520f), label = "restartS")
                            val spin = rememberInfiniteTransition(label = "restartSpin")
                            val spinAngle by spin.animateFloat(0f, 360f,
                                infiniteRepeatable(tween(850, easing = LinearEasing)),
                                label = "restartSpinA")
                            Row(Modifier.fillMaxWidth().height(56.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                                .background(surface2Color())
                                .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Row(Modifier.weight(2.35f).fillMaxHeight().scale(powerScale)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                                    .background(Brush.horizontalGradient(
                                        listOf(powerTop, powerBottom)))
                                    .clickable(interactionSource = powerSrc, indication = null,
                                        enabled = !busy) {
                                        if (data.rootAuthorized == false) {
                                            toast("未授予 root 权限，开关服务需要授权。点下方「申请 root 授权」，或去 SukiSU「超级用户」列表开启本 App")
                                        } else {
                                            busy = true
                                            runAsync({ Store.setService(!data.running) }) { ok, err ->
                                                busy = false; toast(ok ?: err ?: ""); refreshAll(data)
                                            }
                                        }
                                    }.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(36.dp).clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.18f))
                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                        contentAlignment = Alignment.Center) {
                                        Canvas(Modifier.size(36.dp)) {
                                            val inset = 3.5f
                                            val ringSize = androidx.compose.ui.geometry.Size(
                                                size.width - inset * 2, size.height - inset * 2)
                                            drawArc(color = Color.White.copy(alpha = 0.28f),
                                                startAngle = 0f, sweepAngle = 360f,
                                                useCenter = false,
                                                topLeft = Offset(inset, inset), size = ringSize,
                                                style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                                            drawArc(color = Color.White.copy(alpha = 0.95f),
                                                startAngle = if (data.running || busy) arcAngle else -90f,
                                                sweepAngle = if (busy) 150f else if (data.running) 100f else 0f,
                                                useCenter = false,
                                                topLeft = Offset(inset, inset), size = ringSize,
                                                style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                                        }
                                        Icon(PowerIcon,
                                            contentDescription = if (data.running) "停止服务" else "启动服务",
                                            modifier = Modifier.size(22.dp), tint = Color.White)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (busy) "处理中" else if (data.running) "已开启" else "已关闭",
                                            fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                            color = Color.White, maxLines = 1)
                                        Text(if (data.running) "点按停止服务" else "点按启动服务",
                                            fontSize = 11.5.sp, fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.82f), maxLines = 1)
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                Column(Modifier.weight(1f).fillMaxHeight().scale(restartScale)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                                    .background(groupCardColor())
                                    .clickable(interactionSource = restartSrc, indication = null) {
                                        pillBusy = "重启"; onRestart()
                                    },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center) {
                                    Box(Modifier.size(28.dp).clip(CircleShape)
                                        .background(if (pillBusy == "重启") accentSoft()
                                            else surface2Color()),
                                        contentAlignment = Alignment.Center) {
                                        Icon(RestartIcon, contentDescription = "重启",
                                            modifier = Modifier.size(18.dp).graphicsLayer {
                                                if (pillBusy == "重启") rotationZ = spinAngle },
                                            tint = if (pillBusy == "重启") accentColor()
                                                else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.84f))
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text("重启", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        color = if (pillBusy == "重启") accentColor() else text2Color(),
                                        maxLines = 1)
                                }
                            }
                            LaunchedEffect(pillBusy) {
                                if (pillBusy.isNotEmpty()) { delay(4000); pillBusy = "" }
                            }
                            Spacer(Modifier.height(7.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp)
                                .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f)))
                            Spacer(Modifier.height(7.dp))
                            // 总模式行：点开选策略/节点，延迟胶囊右对齐
                            val nowGroup = data.groupNow[data.mainGroup]
                                ?: if (data.running) "读取中" else "未连接"
                            val nowDelay = data.delayOf(nowGroup)
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                    .background(accentSoft())
                                    .clickable { showMainGroup = true }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                    .background(accentSoft()),
                                    contentAlignment = Alignment.Center) {
                                    Icon(MiuixIcons.Link, null,
                                        modifier = Modifier.size(20.dp), tint = accentColor())
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("总模式", fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold, color = accentColor(),
                                        maxLines = 1)
                                    Text(nowGroup, fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    Text(data.leafOf(nowGroup), fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium, color = text2Color(),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.clip(CircleShape).background(surface2Color())
                                    .padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(nowDelay?.let { "${it}ms" }
                                        ?: if (data.running) "测速中" else "未测",
                                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        color = when {
                                            nowDelay == null -> text2Color()
                                            nowDelay < 100 -> green
                                            nowDelay <= 300 -> accentColor()
                                            else -> warnColor()
                                        }, maxLines = 1)
                                }
                                Spacer(Modifier.width(6.dp))
                                Box(Modifier.size(26.dp).clip(CircleShape)
                                    .background(accentColor()),
                                    contentAlignment = Alignment.Center) {
                                    Text("›", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                        color = Color.White)
                                }
                            }
                            Spacer(Modifier.height(7.dp))
                            ModeTabRow(data, toast, inset = true)
                            }
                            if (data.rootAuthorized == false) {
                                Column(Modifier.fillMaxWidth().padding(top = 10.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                    .background(warnColor().copy(alpha = 0.12f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)) {
                                    Text("只读模式 · 未授予 root 权限", fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(3.dp))
                                    Text("状态/模式/连接来自控制器直读；开关、重启、热重载、改配置需要 root。点下方按钮触发授权弹窗，或去 SukiSU「超级用户」列表开启本 App。",
                                        fontSize = 12.5.sp, color = text2Color())
                                    Spacer(Modifier.height(10.dp))
                                    var rootBusy by remember { mutableStateOf(false) }
                                    Box(Modifier.fillMaxWidth().height(46.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                        .background(accentColor())
                                        .clickable(enabled = !rootBusy) {
                                            rootBusy = true
                                            runAsync({ Store.requestRoot() }) { ok, err ->
                                                rootBusy = false
                                                toast(ok ?: err ?: "")
                                                refreshAll(data)
                                            }
                                        }, contentAlignment = Alignment.Center) {
                                        Text(if (rootBusy) "等待授权…" else "申请 root 授权",
                                            fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                            color = Color.White)
                                    }
                                }
                            }
                            if (!data.running && st != null && !data.loading) {
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                    .background(badColor().copy(alpha = 0.10f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("内核未运行" + if (data.controllerError.isNotEmpty())
                                        "：${data.controllerError}" else "，点左上角开关启动",
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    TextButton(text = "启动服务", enabled = !busy, onClick = {
                                        busy = true
                                        runAsync({ Store.setService(true) }) { ok, err ->
                                            busy = false; toast(ok ?: err ?: ""); refreshAll(data)
                                        }
                                    })
                                }
                            }
                        }
                    }
                }
            }
            item {
                // 第二栏：网络延迟
                HomeModule(1) {
                    HomeModuleTitle("02", "网络延迟", "点按卡片重测")
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()
                            .combinedClickable(onClick = { runLatency(true) },
                                onLongClick = { runLatency(true) })
                            .padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("延迟与出口", fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(when {
                                            optimizing -> "正在优选当前组…"
                                            optimizeMsg.isNotEmpty() -> optimizeMsg.replace("Main：", "")
                                            data.delayStamp.isNotEmpty() -> "上次测速 ${data.delayStamp}"
                                            else -> "自动测速中"
                                        }, fontSize = 12.sp, color = text2Color(), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                CompactPill(if (optimizing) "优选中…" else "优选节点",
                                    enabled = !optimizing && data.running, selected = true,
                                    dense = true) { runOptimizeNode() }
                            }
                            Spacer(Modifier.height(9.dp))
                            // vc53 延迟去盒子：三列数字+细分隔，信息一眼扫完
                            Row(Modifier.fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                                .background(surface2Color())
                                .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                latencyTargets.forEachIndexed { idx, (name, _) ->
                                    val ms = latencies[name]
                                    val tone = when {
                                        ms == null -> MiuixTheme.colorScheme.onBackground
                                        ms < 100 -> green
                                        ms <= 250 -> warnColor()
                                        else -> badColor()
                                    }
                                    val animMs by animateIntAsState(ms ?: 0,
                                        tween(220, easing = FastOutSlowInEasing), label = "ms")
                                    Column(Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(when {
                                                    ms != null -> "$animMs"
                                                    testing -> "…"
                                                    name in latencyFailed -> "超时"
                                                    else -> "--"
                                                }, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                color = if (ms == null)
                                                    MiuixTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                                    else tone)
                                            if (ms != null) Text(" ms", fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold, color = tone,
                                                modifier = Modifier.padding(bottom = 3.dp))
                                        }
                                        Text(if (name == "Huawei") "Huawei · 直连" else name,
                                            fontSize = 11.5.sp, fontWeight = FontWeight.Medium,
                                            color = text2Color(), maxLines = 1)
                                    }
                                    if (idx < latencyTargets.lastIndex) Box(
                                        Modifier.width(1.dp).height(34.dp)
                                            .background(MiuixTheme.colorScheme.onBackground
                                                .copy(alpha = 0.07f)))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("↑${Logic.humanBytes(upRate)}/s  ↓${Logic.humanBytes(downRate)}/s",
                                    fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Spacer(Modifier.width(8.dp))
                                Text("累计 ${Logic.humanBytes(data.upTotal)}/${Logic.humanBytes(data.downTotal)}",
                                    fontSize = 11.5.sp, color = text2Color(), maxLines = 1,
                                    modifier = Modifier.weight(1f))
                            }
                            if (egress.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Row(Modifier.fillMaxWidth()
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                    .clickable(enabled = !testing) { runLatency(true) }
                                    .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(MiuixIcons.Location, null,
                                        modifier = Modifier.size(15.dp), tint = accentColor())
                                    Spacer(Modifier.width(5.dp))
                                    Text("出口 $egress", fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f))
                                    Icon(MiuixIcons.Refresh, null,
                                        modifier = Modifier.size(14.dp), tint = accentColor())
                                    Spacer(Modifier.width(3.dp))
                                    Text(if (testing) "测速中" else "刷新",
                                        fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                                        color = accentColor(), maxLines = 1)
                                }
                            } else if (!testing && latencies.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("出口未获取", fontSize = 12.5.sp, color = text2Color())
                            }
                        }
                    }
                }
            }
            item {
                // 第三栏：功能列表（一行一项，后端面板在列表内）
                HomeModule(2) {
                    HomeModuleTitle("03", "功能", "连接 · 订阅 · 规则 · 用户")
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            EntryTile("连接", if (data.loading && st == null) "读取中" else "${minOf(data.connCount, 9999)} 条",
                                MiuixIcons.Community) { showConns = true }
                            EntryDivider()
                            EntryTile("订阅", "${data.existingSubs.size + data.addedSubs.size} 条" +
                                (data.providerInfo.values.map { it.second }.filter { it.isNotEmpty() }
                                    .maxOrNull()?.let { " · " + formatUpdatedAt(it) } ?: ""),
                                MiuixIcons.Download, onClick = onShowSubs)
                            EntryDivider()
                            EntryTile("规则", "自定义 ${data.rules.count { it.s("kind") != "existing" }}",
                                MiuixIcons.ListView, onClick = onShowRules)
                            EntryDivider()
                            EntryTile("用户", "共 $userCount 人",
                                MiuixIcons.Contacts, onClick = onShowUsers)
                            EntryDivider()
                            EntryTile("应用过滤", "分应用代理",
                                MiuixIcons.Layers, onClick = onShowAppFilter)
                            EntryDivider()
                            EntryTile("后端面板", "App 内打开",
                                MiuixIcons.GridView, onClick = onShowBackend)
                            EntryDivider()
                            EntryTile("设置", "安全 · 自启 · 关于",
                                MiuixIcons.Settings, onClick = onShowSettings)
                        }
                    }
                }
            }
        }
    }
    if (showMainGroup) MainGroupSheet(data, toast, apply) { showMainGroup = false }
    if (showConns) ConnectionsSheet(data, toast) { showConns = false }
}



/** 后端面板：App 内 WebView 打开 Zash，不跳外部。
 *  v3.5.0 修完整加载：不用 SecondaryPage 的 graphicsLayer 入场动画
 *  （WebView surface 在 alpha/scale 图层下会白屏/只露头部），改普通
 *  布局；关 wide viewport/overview 缩放（Zash 自适应），开 database/
 *  domStorage/cookie，捕获 console 与 HTTP 错误并可重试清缓存。 */
@Composable
fun BackendPanelPage(onBack: () -> Unit) {
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf("") }
    var reloadTick by remember { mutableIntStateOf(0) }
    var diag by remember { mutableStateOf("") }
    val webRef = remember { mutableStateOf<android.webkit.WebView?>(null) }
    BackHandler {
        val w = webRef.value
        if (w != null && w.canGoBack()) w.goBack() else onBack()
    }
    Column(Modifier.fillMaxSize().background(secondaryBg())) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 112.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable {
                val w = webRef.value
                if (w != null && w.canGoBack()) w.goBack() else onBack()
            }, contentAlignment = Alignment.Center) {
                Icon(MiuixIcons.Back, contentDescription = "返回",
                    modifier = Modifier.size(22.dp))
            }
            Text("后端面板", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f), maxLines = 1)
            IconActionButton(MiuixIcons.Refresh, "刷新面板") {
                loadError = ""; progress = 0; webRef.value?.reload()
            }
        }
        if (progress in 1..99) {
            val frac by animateFloatAsState(progress / 100f, tween(200), label = "webP")
            Box(Modifier.fillMaxWidth().height(3.dp)
                .background(accentColor().copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxWidth(frac).height(3.dp).background(accentColor()))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(reloadTick) {
                AndroidView(factory = { ctx ->
                    android.webkit.WebView(ctx).apply {
                        webRef.value = this
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        settings.allowContentAccess = true
                        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        settings.mixedContentMode =
                            android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.useWideViewPort = false
                        settings.loadWithOverviewMode = false
                        settings.textZoom = 100
                        settings.builtInZoomControls = false
                        settings.displayZoomControls = false
                        android.webkit.CookieManager.getInstance()
                            .setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : android.webkit.WebViewClient() {
                            override fun onPageFinished(
                                view: android.webkit.WebView?, url: String?) {
                                progress = 100
                                // Zash 虚拟列表在 WebView 首帧高度未定会算成 0
                                // 只露头部：注入 resize + 撑满根容器触发重排
                                view?.evaluateJavascript(
                                    "(function(){var d=document;" +
                                    "var st=d.createElement('style');" +
                                    "var H=window.innerHeight;" +
                                    "st.textContent='html,body,#app{height:'+H+'px!important;min-height:'+H+'px!important}'" +
                                    "+'#app>*{height:'+H+'px!important;min-height:0!important}';" +
                                    "d.head.appendChild(st);" +
                                    "window.dispatchEvent(new Event('resize'));" +
                                    "setTimeout(function(){window.dispatchEvent(new Event('resize'))},300);" +
                                    "setTimeout(function(){window.dispatchEvent(new Event('resize'))},1000);" +
                                    "})()", null)
                            }
                            override fun onReceivedError(
                                view: android.webkit.WebView?,
                                req: android.webkit.WebResourceRequest?,
                                err: android.webkit.WebResourceError?,
                            ) {
                                if (req?.isForMainFrame == true)
                                    loadError = "面板加载失败：${err?.description ?: "网络错误"}"
                            }
                            override fun onReceivedHttpError(
                                view: android.webkit.WebView?,
                                req: android.webkit.WebResourceRequest?,
                                resp: android.webkit.WebResourceResponse?,
                            ) {
                                if (req?.isForMainFrame == true)
                                    loadError = "面板加载失败：HTTP ${resp?.statusCode ?: 0}"
                            }
                            override fun onRenderProcessGone(
                                view: android.webkit.WebView?,
                                detail: android.webkit.RenderProcessGoneDetail?,
                            ): Boolean {
                                loadError = "面板渲染进程退出，点重试重新加载"
                                return true
                            }
                        }
                        webChromeClient = object : android.webkit.WebChromeClient() {
                            override fun onProgressChanged(
                                view: android.webkit.WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                            override fun onConsoleMessage(
                                msg: android.webkit.ConsoleMessage?): Boolean {
                                if (msg?.messageLevel() ==
                                    android.webkit.ConsoleMessage.MessageLevel.ERROR &&
                                    progress >= 100 && loadError.isEmpty()) {
                                    // 只记录不遮挡：Zash 自身可恢复错误不打断使用
                                }
                                return true
                            }
                        }
                        loadUrl("http://127.0.0.1:9090/ui/")
                    }
                }, modifier = Modifier.fillMaxSize())
            }
            if (loadError.isNotEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(24.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                    .background(groupCardColor()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(loadError, fontSize = 14.sp, color = badColor(),
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("确认内核运行中、后端端口 9090 可用后重试",
                        fontSize = 12.5.sp, color = text2Color())
                    Spacer(Modifier.height(14.dp))
                    CompactPill("重试") {
                        loadError = ""; progress = 0
                        webRef.value?.clearCache(true); reloadTick++
                    }
                }
            }
        }
        SheetHint("面板在 App 内打开 · 127.0.0.1:9090/ui",
            Modifier.padding(start = 20.dp, top = 6.dp, bottom = 10.dp))
    }
}

/** 后端日志尾巴只读（P0-3，从死代码 BackendPanelPage 救活入口）。 */
@Composable
fun LogsSheet(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    var logs by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var logQuery by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf("全部") }
    val logCtx = LocalContext.current
    fun load() {
        loading = true
        runAsync({ Store.backendLogs() }) { ok, err ->
            loading = false
            logs = ok ?: "读取日志失败：$err"
        }
    }
    LaunchedEffect(Unit) { load() }
    SecondaryPage("后端日志", onBack = onDismiss) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SheetHint("最新日志尾部 · 只读", Modifier.weight(1f))
                CompactPill("复制", enabled = !logs.isNullOrEmpty()) {
                    copyText(logCtx, logs ?: ""); toast("日志已复制")
                }
                Spacer(Modifier.width(8.dp))
                CompactPill(if (loading) "读取中…" else "刷新", enabled = !loading) { load() }
            }
            Spacer(Modifier.height(8.dp))
            SheetSearch(logQuery, { logQuery = it }, "搜索日志", Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("全部", "error", "warning", "info", "debug")) { lv ->
                    CompactPill(lv, selected = levelFilter == lv) { levelFilter = lv }
                }
            }
            Spacer(Modifier.height(8.dp))
            val lg = logs
            when {
                lg == null -> Text("正在读取日志…", fontSize = 14.sp, color = text2Color())
                lg.isBlank() -> Text("日志为空（日志级别 silent 时内核不写日志）",
                    fontSize = 14.sp, color = text2Color())
                else -> {
                    val lines = lg.lines().filter { line ->
                        (levelFilter == "全部" || line.contains(levelFilter, true)) &&
                            (logQuery.isEmpty() || line.contains(logQuery, true))
                    }
                    if (lines.isEmpty()) Text("没有匹配的日志行", fontSize = 13.sp,
                        color = text2Color())
                    else LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(lines) { line ->
                            val tone = when {
                                line.contains("error", true) || line.contains("fatal", true) -> badColor()
                                line.contains("warn", true) -> warnColor()
                                else -> text2Color()
                            }
                            Text(line, fontSize = 11.5.sp, color = tone,
                                modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 全部节点（真实节点，非策略组）：列表/搜索/测速，测速完按原核心
 *  规则自动优选——触发 ALL·延迟最低 url-test 组全量测速由内核选
 *  最低延迟，并把总模式切到该组，回读确认。 */
@Composable
fun AllNodesPage(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    SecondaryPage("全部节点 · ${data.allNodes.size} 个", onBack = onDismiss) {
        AllNodesContent(data, toast, embedded = false)
    }
}
@Composable
fun ColumnScope.AllNodesContent(data: AppData, toast: (String) -> Unit, embedded: Boolean, externalQuery: String? = null) {
    var localQuery by remember { mutableStateOf("") }
    val query = externalQuery ?: localQuery
    var testing by remember { mutableStateOf(false) }
    var delays by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var bestNode by remember { mutableStateOf("") }
    var confirmOptimize by remember { mutableStateOf(false) }
    var pinNode by remember { mutableStateOf<String?>(null) }
    var nodeFilter by remember { mutableStateOf("全部") }
    var sortByName by remember { mutableStateOf(false) }
    val regions = listOf("日本", "香港", "台湾", "新加坡", "美国", "韩国")
    val providers = data.allNodes.map { it.s("provider") }.distinct().filter { it.isNotEmpty() }
    // resolve current effective node through group chain
    var effective = data.groupNow[data.mainGroup] ?: ""
    repeat(4) { effective = data.groupNow[effective] ?: effective }
    val nodes = data.allNodes
        .filter { query.isEmpty() || it.s("name").contains(query, true) ||
            it.s("provider").contains(query, true) }
        .filter { nodeFilter == "全部" || it.s("provider") == nodeFilter ||
            it.s("name").contains(nodeFilter) }
        .let { list ->
            if (sortByName) list.sortedBy { it.s("name") }
            else list.sortedWith(compareBy(
                { delays[it.s("name")] ?: it.d("delay", -1.0).toInt().takeIf { d -> d > 0 } ?: Int.MAX_VALUE },
                { it.s("name") }))
        }
    fun runOptimize() {
        if (!confirmOptimize) { confirmOptimize = true; return }
        confirmOptimize = false
        testing = true
        runAsync({ Store.testAllAndSelectBest(data.mainGroup) }) { ok, err ->
            testing = false
            if (err != null) toast(err)
            else {
                val r = try { Json.parseObj(ok ?: "{}") }
                    catch (e: Throwable) { Json.Obj() }
                bestNode = r.s("best")
                delays = r.o("delays")?.entries?.mapNotNull { (k, v) ->
                    (v as? Number)?.let { k to it.toInt() }
                }?.toMap() ?: emptyMap()
                toast(r.s("msg").ifEmpty { "测速完成" })
                refreshAll(data)
            }
        }
    }
    val hPad = if (embedded) 0.dp else 16.dp
    Row(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("全部节点 · ${data.allNodes.size} 个", fontSize = 15.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
        CompactPill(if (testing) "测速中…" else if (confirmOptimize) "再点确认" else "测速优选",
            enabled = !testing && data.allNodes.isNotEmpty()) { runOptimize() }
    }
    if (externalQuery == null) SheetSearch(query, { localQuery = it }, "搜索节点",
        Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = hPad, vertical = 4.dp)) {
            items(listOf("全部") + providers + regions) { f ->
                CompactPill(f, selected = nodeFilter == f) { nodeFilter = f }
            }
            item {
                CompactPill(if (sortByName) "按名称" else "按延迟",
                    selected = sortByName) { sortByName = !sortByName }
            }
        }
        if (confirmOptimize || bestNode.isNotEmpty() || testing) {
            Text(when {
                testing -> "测速中…（${data.allNodes.size} 个节点）"
                confirmOptimize -> "再点右上测速图标确认：测速并切到延迟最低组"
                else -> "自动优选：$bestNode" + (delays[bestNode]?.let { " · ${it}ms" } ?: "")
            }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = if (bestNode.isNotEmpty() && !confirmOptimize) okColor() else warnColor(),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = hPad, vertical = 4.dp))
        }
            Spacer(Modifier.height(12.dp))
            if (nodes.isEmpty()) {
                GroupCard(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 8.dp)) {
                    UnifiedRow(MiuixIcons.GridView,
                        if (query.isNotEmpty()) "没有匹配「$query」的节点" else "没有读到节点",
                        if (query.isNotEmpty()) "换个关键词试试" else "控制器不通或订阅未更新，先更新订阅再试")
                }
            } else {
                GroupCard(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 8.dp)
                    .then(if (embedded) Modifier.heightIn(max = 520.dp) else Modifier.weight(1f))) {
                    LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(nodes) { idx, n ->
                            val name = n.s("name")
                            val d = delays[name]
                                ?: n.d("delay", -1.0).toInt().takeIf { it > 0 }
                            if (idx > 0) Box(Modifier.fillMaxWidth()
                                .padding(start = 14.dp, end = 10.dp).height(1.dp)
                                .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f)))
                            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .background(if (name == effective) accentSoft() else Color.Transparent)
                                .clickable { pinNode = name }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(4.dp).height(32.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                    .background(if (name == effective) okColor()
                                        else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.12f)))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${n.s("provider")} · ${n.s("type")}",
                                        fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                                        color = text2Color(), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                if (name == bestNode || name == effective) {
                                    Icon(MiuixIcons.Ok, null,
                                        modifier = Modifier.size(18.dp), tint = okColor())
                                    Spacer(Modifier.width(6.dp))
                                }
                                DelayPill(d)
                            }
                            // 点选固定确认（P1）：找含该节点的 Selector 组切换
                            if (pinNode == name) {
                                Row(Modifier.fillMaxWidth()
                                    .padding(start = 26.dp, end = 12.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    SheetHint("固定使用此节点？", Modifier.weight(1f))
                                    CompactPill("测速") {
                                    runAsync({ Store.speedTest(name).toString() }) { ok, err ->
                                        if (err != null) toast("「$name」测速失败")
                                        else {
                                            val ms = ok?.toIntOrNull()
                                            if (ms != null) delays = delays + (name to ms)
                                            toast("「$name」延迟 ${ms ?: "-"}ms")
                                        }
                                    }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    CompactPill("固定") {
                                        pinNode = null
                                        val selGroup = data.groupMembers.entries.firstOrNull { (g, ms2) ->
                                            name in ms2 && (data.groupTypes[g]?.startsWith("Selector") == true)
                                        }?.key
                                        if (selGroup == null) toast("没有可手动固定的策略组包含「$name」，自动组由内核按延迟选")
                                        else runAsync({ Store.switchNode(selGroup, name) }) { ok, err ->
                                            toast(ok ?: err ?: ""); refreshAll(data)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
}

// ---------------- rules page ----------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RulesContent(
    data: AppData,
    toast: (String) -> Unit,
    apply: (String, (Json.Obj) -> String?) -> Unit,
    onAdd: () -> Unit, onEdit: (Int) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var showWifi by remember { mutableStateOf(false) }
    var showTemplates by remember { mutableStateOf(false) }
    BackHandler(enabled = showWifi || showTemplates || menuIndex != null) {
        when { showWifi -> showWifi = false; showTemplates -> showTemplates = false; else -> menuIndex = null }
    }
    // 豆姐 vc53 P1：管理模板是整页，须替换渲染规则页；此前叠在
    // LazyColumn 之后组合，点「更多→管理模板」无可见跳转。
    if (showTemplates) {
        TemplatesSheet(data, apply) { showTemplates = false }
        return
    }
    var confirmDelete by remember { mutableStateOf<Int?>(null) }
    // 自带规则集（existing）不混进用户自定义列表：特殊地址拦截集
    // 只在管理模板锁定展示，防误编辑/删除/开关改走代理（豆姐P0）
    val rules = data.rules.filter { it.s("kind") != "existing" }
    val filtered = data.rules.withIndex().filter { it.value.s("kind") != "existing" }.filter {
        query.isEmpty() || Logic.describeRule(it.value).contains(query, true) ||
            Logic.ruleLine(it.value).contains(query, true)
    }
    val listState = rememberLazyListState()

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item {
                // 搜索胶囊整行；添加在底部整宽主按钮，说明大删
                SheetSearch(query, { query = it }, "搜索规则",
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
            }
            if (rules.isEmpty() && !data.loading) {
                item {
                    GroupCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        UnifiedRow(MiuixIcons.ListView, "还没有自定义规则",
                            "点底部按钮添加第一条")
                    }
                }
            } else {
                item { SectionLabel("自定义规则 · ${rules.size} 条 · 顺序即优先级") }
            // 每条自定义规则单独一张卡（老大定）：域名/类型/处理
            // 方式/后端规则行逐条显示，开关编辑删除各自独立，
            // 增删改经暂存应用写入后端配置。
            filtered.forEach { (index, rule) ->
                item(key = "rule-$index") {
                    val title = listOf(rule.s("value"), rule.s("name"), rule.s("url"))
                        .firstOrNull { it.isNotEmpty() } ?: "未命名规则"
                    val typeLabel = when (rule.s("kind")) {
                        "link" -> "链接名单 · " + Logic.behaviorLabel(rule.s("behavior"))
                        "existing" -> "自带规则集 · " + Logic.behaviorLabel(rule.s("behavior"))
                        else -> Logic.manualLabel(rule.s("type")) + " · " + rule.s("type")
                    }
                    val actionLabel = when (rule.s("action")) {
                        "direct" -> "直连"; "reject" -> "拒绝"
                        else -> "代理" + (rule.s("group").ifEmpty { data.mainGroup }
                            .let { if (it == data.mainGroup) "（总模式）" else "（$it）" })
                    }
                    var swipeX by remember(index) { mutableStateOf(0f) }
                    GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                        Box(Modifier.fillMaxWidth().background(badColor().copy(alpha = 0.12f))) {
                            Text("删除", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                color = badColor(),
                                modifier = Modifier.align(Alignment.CenterEnd)
                                    .padding(end = 20.dp))
                            Row(Modifier.fillMaxWidth().heightIn(min = 72.dp)
                                .offset { IntOffset(swipeX.roundToInt(), 0) }
                                .background(groupCardColor())
                                .pointerInput(index) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            if (swipeX < -90f) confirmDelete = index
                                            swipeX = 0f
                                        },
                                        onDragCancel = { swipeX = 0f },
                                    ) { change, drag ->
                                        change.consume()
                                        swipeX = (swipeX + drag).coerceIn(-130f, 0f)
                                    }
                                }
                                .combinedClickable(onClick = { onEdit(index) },
                                    onLongClick = { menuIndex = index })
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                IconBase(MiuixIcons.ListView)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(title, fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.onBackground,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("$typeLabel → $actionLabel", fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium, color = text2Color(),
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp))
                                    Text(Logic.ruleLine(rule), fontSize = 11.sp,
                                        color = text2Color().copy(alpha = 0.75f),
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 1.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Box(Modifier.size(width = 52.dp, height = 44.dp)
                                    .clickable {
                                        val on = !rule.b("enabled", true)
                                        apply(if (on) "规则已启用" else "规则已停用") { st ->
                                            val arr = st.a("rules").objs()
                                            if (index in arr.indices) arr[index].put("enabled", on)
                                            null
                                        }
                                    }, contentAlignment = Alignment.Center) {
                                    Switch(checked = rule.b("enabled", true),
                                        onCheckedChange = null)
                                }
                                Box(Modifier.size(36.dp).clip(CircleShape)
                                    .clickable { onEdit(index) },
                                    contentAlignment = Alignment.Center) {
                                    Icon(MiuixIcons.Edit, "编辑规则",
                                        modifier = Modifier.size(18.dp), tint = text2Color())
                                }
                                Box(Modifier.size(36.dp).clip(CircleShape)
                                    .clickable { confirmDelete = index },
                                    contentAlignment = Alignment.Center) {
                                    Icon(MiuixIcons.Delete, "删除规则",
                                        modifier = Modifier.size(18.dp), tint = badColor())
                                }
                            }
                        }
                    }
                }
            }
            }
            // 锁定与核对不占界面（老大定）：后台自动核对，
            // 正常静默，仅异常时出现一行提示。
            item {
                var checkWarn by remember { mutableStateOf("") }
                LaunchedEffect(Unit) {
                    runAsync({ Store.loadConfigText() }) { ok, err ->
                        checkWarn = when {
                            err != null || ok == null -> "配置核对失败，点按重试"
                            !ok.contains("RULE-SET,自定义规则,特殊地址") ->
                                "自定义规则集未指向特殊地址，拦截可能失效"
                            rules.any { it.b("enabled", true) && listOf(it.s("value"), it.s("name")).firstOrNull { v -> v.isNotEmpty() }?.let { v -> !ok.contains(v) } == true } ->
                                "自定义规则未全部写入配置，更新订阅后请检查"
                            !Regex("(?m)^log-level:\\s*info").containsMatchIn(ok) ->
                                "log-level 非 info，日志可能不完整"
                            else -> ""
                        }
                    }
                }
                if (checkWarn.isNotEmpty()) {
                    GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                        UnifiedRow(MiuixIcons.Info, "配置核对异常", checkWarn,
                            iconTint = warnColor(),
                            onClick = {
                                checkWarn = ""
                                runAsync({ Store.loadConfigText() }) { ok, err ->
                                    checkWarn = when {
                                        err != null || ok == null -> "配置核对失败，点按重试"
                                        !ok.contains("RULE-SET,自定义规则,特殊地址") ->
                                "自定义规则集未指向特殊地址，拦截可能失效"
                            rules.any { it.b("enabled", true) && listOf(it.s("value"), it.s("name")).firstOrNull { v -> v.isNotEmpty() }?.let { v -> !ok.contains(v) } == true } ->
                                "自定义规则未全部写入配置，更新订阅后请检查"
                                        !Regex("(?m)^log-level:\\s*info").containsMatchIn(ok) ->
                                            "log-level 非 info，日志可能不完整"
                                        else -> ""
                                    }
                                    if (checkWarn.isEmpty()) toast("配置核对正常")
                                }
                            }) { Chevron() }
                    }
                }
            }
            item { SectionLabel("更多") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
                    UnifiedRow(MiuixIcons.Location, "WiFi 过滤",
                        "SSID / MAC 黑白名单 · 热点代理",
                        onClick = { showWifi = true }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Refresh, "更新规则集",
                        "更新全部 rule-providers",
                        onClick = {
                            toast("正在更新规则集…")
                            runAsync({ Store.updateRuleProviders() }) { ok, err ->
                                toast(ok ?: err ?: ""); refreshAll(data)
                            }
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.ListView, "管理模板",
                        "原模块自带规则集 ${data.existingTemplates.size} 条 · 点按改处理方式",
                        iconTint = accentColor(),
                        onClick = { showTemplates = true }) { Chevron() }
                }
            }
        }
    if (showWifi) WifiSheet(data, toast) { showWifi = false }
    confirmDelete?.let { idx ->
        ConfirmSheet("删除规则", "删除后暂存，应用生效后这条规则不再生效。", "删除",
            onDismiss = { confirmDelete = null }) {
            apply("规则已删除") { st ->
                if (idx in 0 until st.a("rules").size) st.a("rules").removeAt(idx)
                null
            }
        }
    }
    val mi = menuIndex
    if (mi != null) {
        AppSheet(show = true, title = "规则操作",
            onDismissRequest = { menuIndex = null }) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
                GroupCard {
                    UnifiedRow(MiuixIcons.Edit, "编辑规则",
                        onClick = { menuIndex = null; onEdit(mi) }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Update, "上移",
                        onClick = {
                            menuIndex = null
                            if (mi > 0) apply("规则已上移") { st ->
                                val arr = st.a("rules")
                                if (mi in 1 until arr.size) {
                                    val tmp = arr[mi]; arr[mi] = arr[mi - 1]; arr[mi - 1] = tmp
                                }; null
                            }
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Download, "下移",
                        onClick = {
                            menuIndex = null
                            apply("规则已下移") { st ->
                                val arr = st.a("rules")
                                if (mi in 0 until arr.size - 1) {
                                    val tmp = arr[mi]; arr[mi] = arr[mi + 1]; arr[mi + 1] = tmp
                                }; null
                            }
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Delete, "删除规则", iconTint = badColor(),
                        onClick = { menuIndex = null; confirmDelete = mi }) { Chevron() }
                }
            }
        }
    }
}

// ---------------- rule add/edit sheet ----------------

@Composable
fun RuleSheet(
    data: AppData, index: Int, prefill: String,
    toast: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, (Json.Obj) -> String?) -> Unit,
) {
    val editing = if (index >= 0) data.rules.getOrNull(index) else null
    var input by remember {
        mutableStateOf(
            when {
                prefill.isNotEmpty() -> prefill
                editing == null -> ""
                editing.s("kind") == "link" -> editing.s("url")
                else -> editing.s("value")
            }
        )
    }
    var action by remember {
        mutableStateOf(
            when (editing?.s("action")) { "direct" -> 0; "reject" -> 1; else -> 2 }
        )
    }
    // group override only when editing a rule already pointing elsewhere,
    // or user explicitly changes it via the secondary menu.
    var groupOverride by remember {
        mutableStateOf(
            if (editing != null && editing.s("action") == "proxy" &&
                editing.s("group").isNotEmpty() && editing.s("group") != data.mainGroup
            ) editing.s("group") else ""
        )
    }
    var showGroups by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val detected = remember(input) { Logic.detectRuleInput(input) }
    val detectError = detected.s("error")
    val effectiveGroup = groupOverride.ifEmpty { data.mainGroup }
    val previewRule = remember(input, action, effectiveGroup) {
        if (detectError.isNotEmpty()) null else {
            val r = detected.deepCopy()
            r.put("action", listOf("direct", "reject", "proxy")[action])
            r.put("group", if (action == 2) effectiveGroup else "")
            r.put("rejectDrop", false); r.put("enabled", true)
            Logic.migrateRule(r)
        }
    }

    AppSheet(
        show = true,
        title = if (showGroups) "选择策略组" else if (index >= 0) "编辑规则" else "添加规则",
        onDismissRequest = { if (showGroups) showGroups = false else onDismiss() },
    ) {
        if (showGroups) {
            GroupPickerContent(data, effectiveGroup) { picked ->
                groupOverride = if (picked == data.mainGroup) "" else picked
                showGroups = false
            }
            return@AppSheet
        }
        Column(
            Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)
                .heightIn(max = 600.dp).verticalScroll(rememberScrollState())
        ) {
            TextField(
                value = input, onValueChange = { input = it },
                label = "域名 / IP 段 / 规则集链接", useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        input.isBlank() -> "如 example.com、1.2.3.0/24 或 .mrs 链接，自动识别"
                        detectError.isNotEmpty() -> detectError
                        else -> "已识别：${previewRule?.let { Logic.describeRule(it) } ?: ""}"
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (input.isNotBlank() && detectError.isNotEmpty())
                        MiuixTheme.colorScheme.error
                    else MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.weight(1f),
                )
                CompactPill("粘贴") {
                    try {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() ?: ""
                        if (clip.isNotBlank()) input = clip.trim() else toast("剪贴板是空的")
                    } catch (e: Throwable) { toast("读取剪贴板失败") }
                }
            }
            Spacer(Modifier.height(12.dp))
            SectionLabel("处理方式")
            Row(Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.055f))
                .padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0 to "直连", 2 to "代理", 1 to "拒绝").forEach { (i, label) ->
                    val sel = i == action
                    val bg by animateColorAsState(
                        if (sel) MiuixTheme.colorScheme.surface else Color.Transparent,
                        tween(220, easing = FastOutSlowInEasing), label = "actBg")
                    val fg by animateColorAsState(
                        if (sel) MiuixTheme.colorScheme.primary
                        else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        tween(120), label = "actFg")
                    Box(Modifier.weight(1f)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(bg).clickable { action = i }
                        .padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 15.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = fg)
                    }
                }
            }
            if (action == 2) {
                Spacer(Modifier.height(10.dp))
                Card {
                    UnifiedRow(MiuixIcons.Link, effectiveGroup,
                        "走总模式策略组" +
                            (data.groupNow[effectiveGroup]?.let { " · 当前 $it" } ?: ""),
                        summaryMaxLines = 10) {
                        CompactPill("更换") { showGroups = true }
                    }
                }
            }
            if (previewRule != null) {
                Spacer(Modifier.height(12.dp))
                Card {
                    UnifiedRow(MiuixIcons.ListView, Logic.previewSentence(previewRule),
                        Logic.ruleLine(previewRule), titleMaxLines = 2, summaryMaxLines = 2)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "暂存保存", modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    enabled = previewRule != null && (action != 2 || effectiveGroup.isNotEmpty()),
                    onClick = {
                        val rule = previewRule ?: return@TextButton
                        onSave(if (index >= 0) "规则已保存" else "规则已添加") { st ->
                            if (index >= 0) {
                                val arr = st.a("rules").objs()
                                if (index !in arr.indices) return@onSave "规则已变化，请刷新"
                                rule.put("enabled", arr[index].b("enabled", true))
                                st.a("rules")[index] = rule
                            } else {
                                val dup = st.a("rules").objs().any {
                                    Logic.ruleLine(it) == Logic.ruleLine(rule) }
                                if (dup) return@onSave "已有相同规则，不重复添加"
                                st.a("rules").add(rule)
                            }
                            null
                        }
                    },
                )
            }
        }
    }

}

@Composable
fun GroupPickerContent(data: AppData, selected: String, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    run {
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            SheetSearch(query, { query = it }, "搜索策略组", Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Card {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    val list = data.groups.filter { query.isEmpty() || it.contains(query, true) }
                    if (list.isEmpty()) UnifiedRow(MiuixIcons.Link, "没有可选策略组",
                        "先在 SurfingTile 里更新订阅")
                    list.forEachIndexed { i, g ->
                        if (i > 0) RowDivider()
                        UnifiedRow(MiuixIcons.Link,
                            g + if (g == data.mainGroup) "（总模式）" else "",
                            data.groupNow[g]?.let { "当前节点：$it" } ?: "",
                            onClick = { onPick(g) }) {
                            if (g == selected) Icon(MiuixIcons.Ok, null,
                                modifier = Modifier.size(18.dp), tint = accentColor())
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun NodePickerContent(data: AppData, selected: String, occupied: Set<String>,
                      toast: (String) -> Unit = {},
                      onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var testedCount by remember { mutableStateOf(0) }
    var localDelays by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    fun delayOfNode(n: Json.Obj): Int =
        localDelays[n.s("name")] ?: n.d("delay", -1.0).toInt()
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SheetSearch(query, { query = it }, "搜索节点", Modifier.weight(1f), height = 44.dp)
            Spacer(Modifier.width(8.dp))
            CompactPill(if (testing) "测速中 $testedCount" else "测速",
                enabled = !testing && data.allNodes.isNotEmpty()) {
                val targets = data.allNodes.filter {
                    query.isEmpty() || it.s("name").contains(query, true)
                }.map { it.s("name") }
                testing = true; testedCount = 0
                val groupsFor = targets.mapNotNull { name ->
                    data.groupMembers.entries.firstOrNull { name in it.value }?.key
                }.distinct().sortedBy { if (it == data.mainGroup) 0 else 1 }
                runAsync({
                    // Provider nodes are not in /proxies/{name}; kernel
                    // group delay is the working per-node test.
                    val done = mutableSetOf<String>()
                    var ok = 0
                    for (g in groupsFor) {
                        val map = try {
                            val r = Json.parseObj(Store.groupDelayTest(g))
                            r.entries.mapNotNull { (k, v) ->
                                (v as? Number)?.let { k to it.toInt() }
                            }.toMap()
                        } catch (e: Throwable) { emptyMap() }
                        for (name in targets) {
                            if (name in done) continue
                            val ms = map[name] ?: continue
                            done.add(name); if (ms > 0) ok++
                            mainHandler.post {
                                localDelays = localDelays + (name to ms)
                                testedCount++
                            }
                        }
                        if (done.size >= targets.size) break
                    }
                    for (name in targets) if (name !in done) {
                        mainHandler.post {
                            localDelays = localDelays + (name to -2)
                            testedCount++
                        }
                    }
                    "测速完成 $ok/${targets.size} 个可用，已按延迟排序"
                }) { ok, err ->
                    testing = false
                    toast(ok ?: err ?: "测速失败")
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        GroupCard {
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                val list = data.allNodes.filter {
                    query.isEmpty() || it.s("name").contains(query, true)
                }.sortedBy { val d = delayOfNode(it); if (d > 0) d.toDouble() else 1e9 }
                if (list.isEmpty()) item {
                    UnifiedRow(MiuixIcons.Link, "没有可选节点", "先更新订阅并测速")
                }
                items(list) { n ->
                    val name = n.s("name")
                    val used = name in occupied && name != selected
                    val d = delayOfNode(n)
                    UnifiedRow(MiuixIcons.Link, name,
                        when {
                            used -> "已被主用户/其他用户占用，不能重复"
                            d > 0 -> "${d}ms"
                            d == -2 -> "测速超时"
                            testing -> "等待测速…"
                            else -> "未测速"
                        },
                        onClick = { if (!used) onPick(name) }) {
                        if (name == selected) Icon(MiuixIcons.Ok, null,
                            modifier = Modifier.size(18.dp), tint = accentColor())
                        else if (used) Text("占用", fontSize = 12.sp,
                            fontWeight = FontWeight.Bold, color = badColor())
                    }
                }
            }
        }
    }
}


@Composable
fun TemplatesSheet(data: AppData,
                   apply: (String, (Json.Obj) -> String?) -> Unit,
                   onDismiss: () -> Unit) {
    SecondaryPage("管理模板 · ${data.existingTemplates.size} 条", onBack = onDismiss) {
        TemplatesContent(data, apply, embedded = false)
    }
}
@Composable
fun TemplatesContent(data: AppData,
                     apply: (String, (Json.Obj) -> String?) -> Unit,
                     embedded: Boolean, externalQuery: String? = null,
                     exactName: String? = null, maxListHeight: Int = 560) {
    var pick by remember { mutableStateOf<Json.Obj?>(null) }
    var localTplQuery by remember { mutableStateOf("") }
    val tplQuery = externalQuery ?: localTplQuery
    var pickGroupFor by remember { mutableStateOf<Json.Obj?>(null) }
    Column(Modifier.fillMaxWidth()
        .padding(horizontal = if (embedded) 0.dp else 12.dp)
        .padding(bottom = if (embedded) 8.dp else 24.dp)) {
        if (!embedded) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("管理模板 · ${data.existingTemplates.size} 条", fontSize = 15.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
            Text("原模块规则集", fontSize = 12.sp, color = text2Color(), maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        SheetHint("改后暂存，更新订阅不丢")
        Spacer(Modifier.height(10.dp))
        SheetSearch(tplQuery, { localTplQuery = it }, "搜索模板", Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        }
        GroupCard(Modifier.fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = maxListHeight.dp)) {
                    itemsIndexed(data.existingTemplates.filter {
                        if (exactName != null) it.s("name") == exactName || it.s("target") == exactName
                        else tplQuery.isEmpty() || it.s("name").contains(tplQuery, true)
                    }) { i, t ->
                        val locked = t.s("name") == "自定义规则"
                        val override = if (locked) null else data.rules.firstOrNull {
                            it.s("kind") == "existing" && it.s("name") == t.s("name") &&
                                it.b("enabled", true) }
                        if (i > 0) RowDivider()
                        UnifiedRow(if (locked) MiuixIcons.Lock else MiuixIcons.ListView,
                            t.s("name"), titleMaxLines = 2, summaryMaxLines = 2,
                            summary = Logic.behaviorLabel(t.s("behavior")) +
                                " · 当前 " + (override?.let { Logic.actionLabel(it) }
                                    ?: t.s("target").ifEmpty { "未引用" }) +
                                if (locked) " · 已锁定" else "",
                            onClick = { if (!locked) pick = t }) {
                            if (!locked) Chevron()
                        }
                    }
            }
        }
    }
    val t = pick
    if (t != null) {
        AppSheet(show = true, title = t.s("name"),
            onDismissRequest = { pick = null }) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
                Card {
                    listOf("direct" to "直连", "reject" to "拒绝", "proxy" to "代理（走总模式）", "proxyGroup" to "代理（选策略组）")
                        .forEachIndexed { i, (act, label) ->
                            if (i > 0) RowDivider()
                            UnifiedRow(when (act) {
                                "direct" -> MiuixIcons.Link
                                "reject" -> MiuixIcons.Lock
                                else -> MiuixIcons.Community
                            }, label, onClick = {
                                if (act == "proxyGroup") { pickGroupFor = t; pick = null; return@UnifiedRow }
                                pick = null
                                apply("模板处理方式已暂存") { st ->
                                    val arr = st.a("rules")
                                    for (i in arr.size - 1 downTo 0) {
                                        val o = arr[i]
                                        if (o is Json.Obj && o.s("kind") == "existing" &&
                                            o.s("name") == t.s("name")) arr.removeAt(i)
                                    }
                                    val r = Json.Obj()
                                    r.put("kind", "existing"); r.put("name", t.s("name"))
                                    r.put("behavior", t.s("behavior"))
                                    r.put("action", act)
                                    r.put("group", if (act == "proxy") data.mainGroup else "")
                                    r.put("enabled", true)
                                    arr.add(0, r)
                                    null
                                }
                            }) { Chevron() }
                        }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Refresh, "恢复默认", onClick = {
                        pick = null
                        apply("模板已恢复默认") { st ->
                            val arr = st.a("rules")
                            for (i in arr.size - 1 downTo 0) {
                                val o = arr[i]
                                if (o is Json.Obj && o.s("kind") == "existing" &&
                                    o.s("name") == t.s("name")) arr.removeAt(i)
                            }
                            null
                        }
                    }) { Chevron() }
                }
            }
        }
    }
    pickGroupFor?.let { t ->
        AppSheet(show = true, title = "代理走哪个策略组",
            onDismissRequest = { pickGroupFor = null }) {
            GroupPickerContent(data, data.mainGroup) { picked ->
                pickGroupFor = null
                apply("模板代理组已暂存") { st ->
                    val arr = st.a("rules")
                    for (i in arr.size - 1 downTo 0) {
                        val o = arr[i]
                        if (o is Json.Obj && o.s("kind") == "existing" &&
                            o.s("name") == t.s("name")) arr.removeAt(i)
                    }
                    val r = Json.Obj()
                    r.put("kind", "existing"); r.put("name", t.s("name"))
                    r.put("behavior", t.s("behavior")); r.put("action", "proxy")
                    r.put("group", picked); r.put("enabled", true)
                    arr.add(0, r); null
                }
            }
        }
    }
}

// ---------------- users page ----------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UsersPage(
    data: AppData, padding: PaddingValues,
    toast: (String) -> Unit,
    apply: (String, (Json.Obj) -> String?) -> Unit,
    onAdd: () -> Unit, onEdit: (Int) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var shareName by remember { mutableStateOf<String?>(null) }
    var confirmDeleteUser by remember { mutableStateOf<String?>(null) }
    var menuName by remember { mutableStateOf<String?>(null) }
    var showTotalMode by remember { mutableStateOf(false) }
    BackHandler(enabled = showTotalMode) { showTotalMode = false }
    var editPreset by remember { mutableStateOf<Json.Obj?>(null) }
    val port = data.status?.s("mixedPort", "7890")?.toIntOrNull() ?: 7890
    val host = data.status?.s("lanIp", "") ?: ""
    val defaults = data.effState?.o("userDefaults")
    val defMode = defaults?.s("mode") ?: "fixed"
    val defAction = defaults?.s("action") ?: "proxy"
    val defGroup = defaults?.s("group") ?: ""
    fun modeLabel(mode: String, group: String, action: String): String = when (action) {
        "direct" -> "直连"; "reject" -> "拒绝"
        else -> when (mode) {
            "round" -> "轮流换节点"
            "group" -> "指定组 · $group"
            "node" -> "指定节点 · $group"
            else -> "固定随机节点"
        }
    }
    val names = LinkedHashSet<String>()
    data.authUsers.forEach { names.add(it.s("name")) }
    data.users.forEach { names.add(it.s("name")) }
    data.connUsers.keys.forEach { names.add(it) }
    // Main user (phone itself) never listed.
    names.remove("局域网设备 $host")
    val onlineCount = names.count { (data.connUsers[it]?.d("count", 0.0) ?: 0.0) > 0 }
    fun stateIndex(name: String) = data.users.indexOfFirst { it.s("name") == name }
    fun presetFor(name: String): Json.Obj {
        val idx = stateIndex(name)
        if (idx >= 0) return data.users[idx]
        val auth = data.authUsers.firstOrNull { it.s("name") == name }
        val u = Json.Obj()
        u.put("name", name)
        if (name.startsWith("局域网设备 "))
            u.put("ip", name.removePrefix("局域网设备 ").trim())
        u.put("password", auth?.s("password") ?: "")
        u.put("mode", defMode); u.put("group", defGroup); u.put("action", defAction)
        u.put("expiresAt", ""); u.put("note", ""); u.put("enabled", true)
        u.put("external", true)
        return u
    }
    // 定版：用户整页，底部整宽添加，条数少不硬加搜索
    SecondaryPage("用户", onBack = { onBack?.invoke() },
        bottomAddText = "+ 添加用户", onBottomAdd = onAdd) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item { SectionLabel("7891 自动分配 · 无需密码") }
            item {
                val autoEnabled = data.effState?.b("autoPortEnabled", false) ?: false
                val autoPort = data.effState?.d("autoPort", 7891.0)?.toInt()?.takeIf { it > 0 } ?: 7891
                var portText by remember(autoPort) { mutableStateOf(autoPort.toString()) }
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    UnifiedSwitchRow(MiuixIcons.Link, "开启 $autoPort 端口",
                        "填 http://127.0.0.1:$autoPort 自动分配",
                        autoEnabled) { on ->
                        val p = portText.toIntOrNull() ?: 7891
                        apply(if (on) "已开启 ${p} 自动分配" else "已关闭自动分配端口") { st ->
                            st.put("autoPortEnabled", on); st.put("autoPort", p.toDouble()); null
                        }
                    }
                    RowDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        TextField(value = portText, onValueChange = { portText = it.filter { c -> c.isDigit() }.take(5) },
                            label = "端口（默认7891）", useLabelAsPlaceholder = true, singleLine = true,
                            modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        CompactPill("复制链接") {
                            val p = portText.toIntOrNull() ?: 7891
                            copyText(context, "http://127.0.0.1:$p"); toast("已复制 http://127.0.0.1:$p")
                        }
                    }
                }
            }
            item { SectionLabel("总模式 · 在线 $onlineCount / 共 ${names.size} 个") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    UnifiedRow(MiuixIcons.Settings,
                        "总模式 · ${modeLabel(defMode, defGroup, defAction)}",
                        "默认分配 · 避开主用户当前节点",
                        onClick = { showTotalMode = true }) { Chevron() }
                }
            }
            item { SectionLabel("软件账号") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    if (names.isEmpty()) {
                        UnifiedRow(MiuixIcons.Contacts, "暂无软件账号",
                            "点底部按钮给软件建专属账号")
                    }
                    names.forEachIndexed { pos, name ->
                        val idx = stateIndex(name)
                        val su = if (idx >= 0) data.users[idx] else null
                        val conn = data.connUsers[name]
                        val online = (conn?.d("count", 0.0) ?: 0.0) > 0
                        val mode = su?.s("mode") ?: defMode
                        val group = su?.s("group") ?: defGroup
                        val action = su?.s("action")?.ifEmpty { "proxy" } ?: defAction
                        val expired = su != null && Logic.userExpired(su, null)
                        if (pos > 0) Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp).height(1.dp).background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f)))
                        // 单击切换策略/节点，开关只在开关位置生效
                        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .combinedClickable(onClick = { editPreset = presetFor(name) },
                                onLongClick = { menuName = name })
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            IconBase(MiuixIcons.Contacts,
                                if (online) okColor() else Color.Unspecified)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                    color = MiuixTheme.colorScheme.onBackground,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text((if (online)
                                    "在线 · ${conn!!.d("count", 0.0).toInt()} 连接 · " +
                                        Logic.humanBytes(conn.d("up", 0.0) + conn.d("down", 0.0)) +
                                        (if (conn.s("node").isNotEmpty()) " · ${conn.s("node")}" else "")
                                else "离线") + " · " + modeLabel(mode, group, action) +
                                    (if (su == null) "（跟随总模式）" else "") +
                                    (if (expired) " · 已过期" else ""),
                                    fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                    color = text2Color(),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp))
                            }
                            Box(Modifier.size(40.dp).clip(CircleShape)
                                .clickable { menuName = name },
                                contentAlignment = Alignment.Center) {
                                Text("⋯", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    color = text2Color())
                            }
                            Switch(checked = su?.b("enabled", true) ?: true,
                                onCheckedChange = { on ->
                                    apply(if (on) "用户已启用" else "用户已停用") { st ->
                                        val arr = st.a("users").objs()
                                        val i = arr.indexOfFirst { it.s("name") == name }
                                        if (i >= 0) arr[i].put("enabled", on)
                                        else {
                                            val u = presetFor(name)
                                            u.put("enabled", on); u.put("custom", true)
                                            st.a("users").add(u)
                                        }
                                        null
                                    }
                                })
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
    if (showTotalMode) {
        TotalModeSheet(data, toast, apply) { showTotalMode = false }
    }
    val preset = editPreset
    if (preset != null) {
        UserSheet(data, stateIndex(preset.s("name")), toast,
            onDismiss = { editPreset = null }, preset = preset) { success, mutate ->
            applyChange(data, success, mutate) { ok, err ->
                toast(ok ?: err ?: ""); if (ok != null) editPreset = null
            }
        }
    }
    if (menuName != null) {
        val name = menuName!!
        val u = presetFor(name)
        AppSheet(show = true, title = name,
            onDismissRequest = { menuName = null }) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
                Card {
                    UnifiedRow(MiuixIcons.Edit, "切换节点与规则",
                        onClick = { menuName = null; editPreset = u }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Share, "分享代理链接",
                        onClick = { menuName = null; shareName = name }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Copy, "复制代理链接",
                        onClick = {
                            menuName = null
                            copyText(context, Logic.proxyLink(u, port))
                            toast("已复制代理链接")
                        }) { Chevron() }
                    if (stateIndex(name) >= 0) {
                        RowDivider()
                        UnifiedRow(MiuixIcons.Delete, "删除本 App 的用户设置",
                            "配置自带用户删除后恢复跟随总模式", iconTint = badColor(),
                            onClick = { menuName = null; confirmDeleteUser = name }) { Chevron() }
                    }
                }
            }
        }
    }
    confirmDeleteUser?.let { name ->
        ConfirmSheet("删除用户设置", "删除「$name」在本 App 的分配设置，配置自带用户会恢复跟随总模式。", "删除",
            onDismiss = { confirmDeleteUser = null }) {
            apply("用户设置已删除") { st ->
                val arr = st.a("users")
                for (i in arr.size - 1 downTo 0) {
                    val o = arr[i]
                    if (o is Json.Obj && o.s("name") == name) arr.removeAt(i)
                }
                if (arr.size == 0) st.put("allowEmptyAuth", true)
                null
            }
        }
    }
    if (shareName != null) {
        val u = presetFor(shareName!!)
        val text = Logic.proxyLink(u, port)
        AppSheet(show = true, title = "分享给 ${u.s("name")}",
            onDismissRequest = { shareName = null }) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                val bmp = remember(text) { qrBitmap(text, 640) }
                if (bmp != null) {
                    Image(bmp.asImageBitmap(), contentDescription = "代理链接二维码",
                        modifier = Modifier.size(220.dp).background(Color.White).padding(12.dp))
                    Spacer(Modifier.height(16.dp))
                }
                Text("⚠ 分享内容含明文密码，只发给要用的人", fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, color = warnColor())
                Spacer(Modifier.height(10.dp))
                Card(Modifier.fillMaxWidth()) {
                    UnifiedRow(MiuixIcons.Link, text.replace("\n", " · "),
                        titleMaxLines = 3)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    TextButton(text = "复制", modifier = Modifier.weight(1f), onClick = {
                        copyText(context, text); toast("已复制代理链接")
                    })
                    Spacer(Modifier.width(12.dp))
                    TextButton(text = "分享", modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(), onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
                            }
                            try {
                                context.startActivity(Intent.createChooser(send, "分享代理链接"))
                            } catch (e: Throwable) { toast("没有可用的分享应用，已可复制") }
                        })
                }
            }
        }
    }
}

@Composable
fun TotalModeSheet(
    data: AppData, toast: (String) -> Unit,
    apply: (String, (Json.Obj) -> String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaults = data.effState?.o("userDefaults")
    var action by remember {
        mutableStateOf(when (defaults?.s("action")) { "direct" -> 0; "reject" -> 1; else -> 2 })
    }
    var mode by remember {
        mutableStateOf(when (defaults?.s("mode")) { "round" -> 1; "group" -> 2; else -> 0 })
    }
    var group by remember { mutableStateOf(defaults?.s("group") ?: "") }
    var showGroups by remember { mutableStateOf(false) }
    AppSheet(show = true,
        title = if (showGroups) "选择策略组" else "总模式",
        onDismissRequest = { if (showGroups) showGroups = false else onDismiss() }) {
        if (showGroups) {
            GroupPickerContent(data, group) { picked -> group = picked; showGroups = false }
            return@AppSheet
        }
        Column(
            Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)
                .heightIn(max = 600.dp).verticalScroll(rememberScrollState())
        ) {
            SheetHint("新用户默认按此分配 · 单独改过的用户不受影响")
            Spacer(Modifier.height(8.dp))
            SectionLabel("处理方式")
            Segmented(listOf("直连", "代理", "拒绝"), listOf(0, 2, 1).indexOf(action)) { action = listOf(0, 2, 1)[it] }
            if (action == 2) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("节点分配")
                Segmented(listOf("固定随机", "轮流", "指定组"), mode) { mode = it }
                if (mode == 2) {
                    Spacer(Modifier.height(8.dp))
                    Card {
                        UnifiedRow(MiuixIcons.Link, group.ifEmpty { "选择策略组" },
                            data.groupNow[group]?.let { "当前节点：$it" } ?: "",
                            iconTint = accentColor(),
                            onClick = { showGroups = true }) { Chevron() }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                TextButton(text = "暂存保存总模式", modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    enabled = action != 2 || mode != 2 || group.isNotEmpty(),
                    onClick = {
                        val authNames = data.authUsers.map { it.s("name") to it.s("password") }
                        onDismiss()
                        apply("总模式已保存") { st ->
                            val d = Json.Obj()
                            d.put("mode", listOf("fixed", "round", "group")[mode])
                            d.put("group", if (mode == 2) group else "")
                            d.put("action", listOf("direct", "reject", "proxy")[action])
                            st.put("userDefaults", d)
                            // apply to incoming/config users that are not customized
                            for ((name, pwd) in authNames) {
                                val arr = st.a("users").objs()
                                val i = arr.indexOfFirst { it.s("name") == name }
                                if (i >= 0 && arr[i].b("custom", false)) continue
                                val u = if (i >= 0) arr[i] else Json.Obj()
                                u.put("name", name); u.put("password", pwd)
                                u.put("mode", d.s("mode")); u.put("group", d.s("group"))
                                u.put("action", d.s("action")); u.put("external", true)
                                if (u.get("enabled") == null) u.put("enabled", true)
                                if (i < 0) st.a("users").add(u)
                            }
                            null
                        }
                    })
            }
        }
    }
}

fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("surfing", text))
}

fun qrBitmap(text: String, size: Int): Bitmap? = try {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) for (y in 0 until size) {
        bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    bmp
} catch (e: Throwable) { null }

@Composable
fun UserSheet(
    data: AppData, index: Int,
    toast: (String) -> Unit,
    onDismiss: () -> Unit,
    preset: Json.Obj? = null,
    onSave: (String, (Json.Obj) -> String?) -> Unit,
) {
    val defaults = data.effState?.o("userDefaults")
    val editing = preset ?: if (index >= 0) data.users.getOrNull(index) else null
    val external = editing?.b("external", false) ?: false
    var name by remember { mutableStateOf(editing?.s("name")?.ifEmpty { null } ?: run {
        var candidate = ""
        do { candidate = "user_" + Logic.genPassword(6).lowercase() }
        while (data.users.any { it.s("name") == candidate } ||
            data.authUsers.any { it.s("name") == candidate })
        candidate
    }) }
    var password by remember { mutableStateOf(editing?.s("password") ?: Logic.genPassword(10)) }
    var action by remember {
        mutableStateOf(when (editing?.s("action") ?: defaults?.s("action")) {
            "direct" -> 0; "reject" -> 1; else -> 2
        })
    }
    var mode by remember {
        mutableStateOf(when (editing?.s("mode") ?: defaults?.s("mode")) {
            "round" -> 1; "group" -> 2; "node" -> 3; else -> 0
        })
    }
    var group by remember { mutableStateOf(editing?.s("group") ?: defaults?.s("group") ?: "") }
    var expires by remember { mutableStateOf(editing?.s("expiresAt") ?: "") }
    var note by remember { mutableStateOf(editing?.s("note") ?: "") }
    var showGroups by remember { mutableStateOf(false) }
    var showNodes by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    val userCtx = LocalContext.current
    val occupiedNodes = remember(data.groupNow, data.users, data.connUsers, name) {
        var mainNode = data.groupNow[data.mainGroup] ?: ""
        repeat(4) { mainNode = data.groupNow[mainNode] ?: mainNode }
        val set = mutableSetOf<String>()
        if (mainNode.isNotEmpty()) set.add(mainNode)
        data.users.filter { it.s("name") != name && it.b("enabled", true) }
            .forEach { if ((it.s("mode") == "group" || it.s("mode") == "node") &&
                it.s("group").isNotEmpty()) set.add(it.s("group")) }
        data.connUsers.forEach { (k, v) ->
            if (k != name && v.s("node").isNotEmpty()) set.add(v.s("node")) }
        set
    }

    AppSheet(show = true,
        title = if (showNodes) "选择指定节点" else if (showGroups) "选择策略组"
            else if (editing != null) "切换节点与规则 · ${editing.s("name")}" else "添加用户",
        onDismissRequest = { when { showNodes -> showNodes = false; showGroups -> showGroups = false; else -> onDismiss() } }) {
        if (showNodes) {
            NodePickerContent(data, group, occupiedNodes, toast) { picked ->
                group = picked; showNodes = false
            }
            return@AppSheet
        }
        if (showGroups) {
            GroupPickerContent(data, group) { picked -> group = picked; showGroups = false }
            return@AppSheet
        }
        Column(
            Modifier.padding(horizontal = 16.dp).padding(bottom = 20.dp)
                .heightIn(max = 700.dp)
        ) {
          Column(Modifier.weight(1f, fill = false)
                .verticalScroll(rememberScrollState())) {
            if (external) {
                SheetHint("配置自带用户 · 只改本 App 分配规则")
                Spacer(Modifier.height(10.dp))
            }
            if (external) {
                Card(Modifier.fillMaxWidth()) {
                    UnifiedRow(MiuixIcons.Contacts, name, "配置自带账号 · 用户名/密码不可改")
                }
            } else {
                Text("用户名", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                    color = text2Color(), modifier = Modifier.padding(bottom = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(value = name, onValueChange = { name = it.trim() },
                        label = "用户名（自动生成，可改）", useLabelAsPlaceholder = true, singleLine = true,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    CompactPill("随机") {
                        var candidate = ""
                        do { candidate = "user_" + Logic.genPassword(6).lowercase() }
                        while (data.users.any { it.s("name") == candidate } ||
                            data.authUsers.any { it.s("name") == candidate })
                        name = candidate
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("密码", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                    color = text2Color(), modifier = Modifier.padding(bottom = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(value = if (showPassword) password else "•".repeat(password.length.coerceAtLeast(6)),
                        onValueChange = { if (showPassword) password = it },
                        label = "密码", useLabelAsPlaceholder = true, singleLine = true,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    CompactPill(if (showPassword) "隐藏" else "显示") { showPassword = !showPassword }
                    Spacer(Modifier.width(6.dp))
                    CompactPill("复制") { copyText(userCtx, password); toast("密码已复制") }
                    Spacer(Modifier.width(6.dp))
                    CompactPill("随机") { password = Logic.genPassword(10) }
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionLabel("处理方式")
            Segmented(listOf("直连", "代理", "拒绝"), listOf(0, 2, 1).indexOf(action)) { action = listOf(0, 2, 1)[it] }
            if (action == 2) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("节点分配")
                Segmented(listOf("固定随机", "轮流", "指定组", "指定节点"), mode) { mode = it }
                Text(
                    when (mode) {
                        1 -> "每次连接换一个节点，出口 IP 会变"
                        2 -> "固定走所选策略组"
                        3 -> "固定走所选具体节点，不与他人重复"
                        else -> "每人固定一个随机节点，出口稳定（推荐）"
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SheetHint("避开主用户与他人已用节点", Modifier.weight(1f))
                    CompactPill("自动优选") {
                        // Best measured node not used by main user or
                        // other accounts; pin it as this user's target.
                        var mainNode = data.groupNow[data.mainGroup] ?: ""
                        repeat(4) { mainNode = data.groupNow[mainNode] ?: mainNode }
                        val occupied = mutableSetOf(mainNode)
                        data.users.filter { it.s("name") != name }
                            .forEach { if (it.s("group").isNotEmpty()) occupied.add(it.s("group")) }
                        data.connUsers.forEach { (k, v) ->
                            if (k != name && v.s("node").isNotEmpty()) occupied.add(v.s("node")) }
                        val best = data.allNodes
                            .filter { it.d("delay", -1.0) > 0 && it.s("name") !in occupied }
                            .minByOrNull { it.d("delay", 1e9) }
                        if (best == null) toast("没有已测速的可用节点，先去全部节点测速")
                        else {
                            mode = 3; group = best.s("name")
                            toast("已优选 ${best.s("name")}（上次测速 ${best.d("delay", 0.0).toInt()}ms，可能已过期），暂存保存后生效")
                        }
                    }
                }
                if (mode == 2 || mode == 3) {
                    Spacer(Modifier.height(8.dp))
                    Card {
                        UnifiedRow(MiuixIcons.Link,
                            group.ifEmpty { if (mode == 3) "选择指定节点" else "选择策略组" },
                            if (mode == 3) "具体节点 · 已占用节点不可选"
                            else data.groupNow[group]?.let { "当前节点：$it" } ?: "",
                            iconTint = accentColor(),
                            onClick = { if (mode == 3) showNodes = true else showGroups = true }) { Chevron() }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TextField(value = expires, onValueChange = { expires = it.trim() },
                label = "到期日期 YYYY-MM-DD（空=长期）", useLabelAsPlaceholder = true, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            TextField(value = note, onValueChange = { note = it },
                label = "备注（可选）", useLabelAsPlaceholder = true, singleLine = true,
                modifier = Modifier.fillMaxWidth())
          }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 50.dp))
                Spacer(Modifier.width(12.dp))
                TextButton(text = "暂存保存", modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    enabled = (external || (name.matches(Regex("^[A-Za-z0-9_-]{1,32}$")) && password.isNotEmpty())) &&
                        (action != 2 || (mode != 2 && mode != 3) || group.isNotEmpty()),
                    onClick = {
                        if (expires.isNotEmpty()) {
                            val okDate = try {
                                java.time.LocalDate.parse(expires); true
                            } catch (e: Throwable) { false }
                            if (!okDate) { toast("到期日期不合法，请填 YYYY-MM-DD"); return@TextButton }
                        }
                        // 固定随机保持 fixed，不擅自跳指定组（老大 bug）
                        if (action == 2 && mode == 3 && group in occupiedNodes) {
                            toast("该节点已被主用户或其他用户占用，不能重复"); return@TextButton
                        }
                        if (action == 2 && mode == 2) {
                            var leaf = data.groupNow[group] ?: ""
                            repeat(4) { leaf = data.groupNow[leaf] ?: leaf }
                            if (leaf.isNotEmpty() && leaf in occupiedNodes) {
                                toast("该策略组当前节点已被占用，不能重复"); return@TextButton
                            }
                        }
                        onSave(if (editing != null) "用户已保存" else "用户已添加") { st ->
                            val u = Json.Obj()
                            u.put("name", name); u.put("password", password)
                            u.put("mode", listOf("fixed", "round", "group", "node")[mode])
                            u.put("group", if (mode == 2 || mode == 3) group else "")
                            u.put("action", listOf("direct", "reject", "proxy")[action])
                            u.put("expiresAt", expires); u.put("note", note)
                            u.put("enabled", editing?.b("enabled", true) ?: true)
                            u.put("external", external); u.put("custom", true)
                            if (editing != null && editing.s("ip").isNotEmpty()) u.put("ip", editing.s("ip"))
                            if (external) {
                                if (action == 2 && (mode == 2 || mode == 3) && group.isEmpty())
                                    return@onSave "选了指定组但没选策略组"
                                val arr = st.a("users").objs()
                                val i = arr.indexOfFirst { it.s("name") == name }
                                if (i >= 0) st.a("users")[i] = u else st.a("users").add(u)
                                null
                            } else {
                                val others = st.a("users").objs()
                                    .filterIndexed { i, _ -> i != index }
                                val err = Logic.validateUser(u, others)
                                if (err.isNotEmpty()) err
                                else if (password.isEmpty()) "密码不能为空"
                                else {
                                    if (index >= 0) {
                                        if (index >= st.a("users").size)
                                            return@onSave "用户已变化，请刷新"
                                        st.a("users")[index] = u
                                    } else st.a("users").add(u)
                                    null
                                }
                            }
                        }
                    })
            }
        }
    }
}


/** UID 应用断网（原版 v7.9）：名单内应用直接断网，默认锁定项不可移除。 */
@Composable
fun BlockPage(toast: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loaded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val apps = remember {
        try {
            val pm = ctx.packageManager
            pm.getInstalledApplications(0).map { ai ->
                ai.packageName to pm.getApplicationLabel(ai).toString()
            }.sortedBy { it.second.lowercase() }
        } catch (e: Throwable) { emptyList() }
    }
    LaunchedEffect(Unit) {
        runAsync({ Store.blockList().joinToString("\n") }) { ok, err ->
            if (err != null) toast("读取断网名单失败：$err")
            else { loaded = true; blocked = (ok ?: "").lines().filter { it.isNotEmpty() }.toSet() }
        }
    }
    SecondaryPage("UID 应用断网", onBack = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("打开开关的应用将被直接断网（TCP RST / 其余 REJECT），立即生效。默认锁定项不可移除。",
                fontSize = 12.5.sp, color = text2Color())
            Spacer(Modifier.height(10.dp))
            TextField(value = query, onValueChange = { query = it },
                label = "搜索应用", useLabelAsPlaceholder = true, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            if (!loaded) Text("正在读取名单…", fontSize = 13.sp, color = text2Color())
        }
        val shown = apps.filter { query.isEmpty() || it.second.contains(query, true) || it.first.contains(query, true) }
            .sortedByDescending { it.first in blocked }
        LazyColumn(Modifier.fillMaxSize()) {
        items(shown, key = { it.first }) { (pkg, label) ->
            val locked = pkg == "com.mobiletools.systemhelper"
            GroupCard(Modifier.padding(horizontal = 16.dp, vertical = 3.dp)) {
                UnifiedSwitchRow(MiuixIcons.GridView, label,
                    if (locked) "$pkg · 默认锁定" else pkg, pkg in blocked) { on ->
                    if (!loaded) return@UnifiedSwitchRow
                    runAsync({ Store.setBlocked(pkg, on) }) { ok, err ->
                        if (err != null) toast(err)
                        else { blocked = if (on) blocked + pkg else blocked - pkg; toast(ok ?: "") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
        }

    }
}

// ---------------- settings page ----------------

@Composable
fun SettingsPage(
    data: AppData, padding: PaddingValues,
    toast: (String) -> Unit,
    apply: (String, (Json.Obj) -> String?) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var secret by remember { mutableStateOf("") }
    var secretLoaded by remember { mutableStateOf(false) }
    var secretShown by remember { mutableStateOf(false) }
    var confirmShowSecret by remember { mutableStateOf(false) }
    var confirmWriteSecret by remember { mutableStateOf(false) }
    var generatedSecret by remember { mutableStateOf("") }
    var confirmHotReload by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    LaunchedEffect(data.stateLoaded) {
        // 只初始化一次，刷新不重置正在输入的 secret
        if (data.stateLoaded && !secretLoaded) {
            secret = data.effState?.s("secret") ?: ""; secretLoaded = true
        }
    }
    var showMainGroup by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showAppFilter by remember { mutableStateOf(false) }
    var showWifi by remember { mutableStateOf(false) }
    var showConns by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showBlock by remember { mutableStateOf(false) }
    var cfgSet by remember { mutableStateOf<Json.Obj?>(null) }
    var proxyMethod by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        runAsync({ Json.write(Store.loadConfigSettings()) }) { ok, _ ->
            if (ok != null) cfgSet = Json.parse(ok) as? Json.Obj
        }
        runAsync({ Store.proxyMethod() }) { ok, _ -> if (ok != null) proxyMethod = ok }
    }
    var showImport by remember { mutableStateOf(false) }
    BackHandler(enabled = showLogs || showMainGroup || showRules || showAppFilter ||
        showWifi || showConns || showBackup || showImport || showBlock) {
        when {
            showBlock -> showBlock = false
            showImport -> showImport = false; showBackup -> showBackup = false
            showConns -> showConns = false; showWifi -> showWifi = false
            showAppFilter -> showAppFilter = false; showRules -> showRules = false
            showMainGroup -> showMainGroup = false; else -> showLogs = false
        }
    }
    val ctx = LocalContext.current
    var bootAuto by remember { mutableStateOf(Store.getBool(ctx, "boot_autostart", false)) }
    var bootBusy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // 以模块真实状态为准（manual/disable 文件），不只看 App 偏好
        runAsync({ Store.bootAutostartState() }) { ok, _ ->
            if (ok != null) bootAuto = ok == "on"
        }
    }
    var notifyOn by remember { mutableStateOf(Store.getBool(ctx, "notify_enabled", false)) }
    val status = data.status
    val allowLan = data.effState?.b("allowLan", true) ?: true

    SecondaryPage("设置", onBack = { onBack?.invoke() }) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item { SectionLabel("安全") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    UnifiedSwitchRow(MiuixIcons.Community, "允许局域网连接",
                        "${data.mixedPort} 共享用户与热点设备需要开启", allowLan) { on ->
                        apply(if (on) "已允许局域网连接" else "已关闭局域网连接") { st ->
                            st.put("allowLan", on); null
                        }
                    }
                    RowDivider()
                    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                        if (secretShown) {
                            TextField(
                                value = secret, onValueChange = { secret = it.trim() },
                                label = "控制器 secret（空=不设置）", useLabelAsPlaceholder = true,
                                singleLine = true, modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                // 上方只反映实际已生效的 secret（status.secretSet），生成/输入未保存不算已设置
                                Text(if (status?.b("secretSet", false) != true) "secret：未设置" else "secret：••••••••（已遮罩）",
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f))
                                CompactPill("查看/修改") { confirmShowSecret = true }
                            }
                        }
                        if (status?.b("secretSet", false) != true) {
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .background(badColor().copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("⚠ 未设置 secret，局域网可控制内核；确认后才写入",
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    color = badColor(), modifier = Modifier.weight(1f))
                            }
                        } else {
                            SheetHint("当前已设置 secret", Modifier.padding(top = 8.dp))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactPill("一键生成 secret") {
                                    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
                                    val rnd = java.security.SecureRandom()
                                    generatedSecret = (1..24).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
                                    secret = generatedSecret
                                    toast("已生成（未写入），复制保存后点下方确认写入")
                            }
                            CompactPill("复制", enabled = secret.isNotEmpty()) {
                                copyText(ctx, secret); toast("secret 已复制")
                            }
                        }
                        if (generatedSecret.isNotEmpty() && secret == generatedSecret) {
                            Text("新 secret：••••••••••••（待保存，未写入，未生效）",
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            text = "暂存保存 secret", modifier = Modifier.fillMaxWidth(),
                            enabled = secret.isNotEmpty(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = {
                                if (!secret.matches(Regex("^[A-Za-z0-9._-]*$"))) {
                                    toast("secret 只能用字母、数字、.、_、-")
                                } else confirmWriteSecret = true
                            },
                        )
                    }
                }
            }
            item { SectionLabel("配置与通用") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    UnifiedRow(MiuixIcons.Copy, "配置备份", "备份 / 恢复 config.yaml",
                        onClick = { showBackup = true }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Info, "后端日志", "内核日志尾巴，只读",
                        onClick = { showLogs = true }) { Chevron() }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Refresh, "开机自启",
                        if (bootBusy) "正在写入模块并回读…" else "开机后自动启动核心",
                        bootAuto) { on ->
                        if (bootBusy) return@UnifiedSwitchRow
                        bootBusy = true
                        runAsync({ Store.setBootAutostart(on) }) { ok, err ->
                            bootBusy = false
                            if (err != null) toast(err) else {
                                bootAuto = on
                                Store.putBool(ctx, "boot_autostart", on)
                                toast(ok ?: "")
                            }
                        }
                    }
                    RowDivider()
                    var hideIcon by remember { mutableStateOf(
                        try {
                            ctx.packageManager.getComponentEnabledSetting(
                                android.content.ComponentName(ctx, "com.qq667966.surfingallinone.LauncherAlias")) ==
                                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                        } catch (e: Throwable) { false }) }
                    UnifiedSwitchRow(MiuixIcons.GridView, "隐藏桌面图标",
                        "隐藏后从控制中心磁贴或模块面板打开本 App", hideIcon) { hide ->
                        try {
                            ctx.packageManager.setComponentEnabledSetting(
                                android.content.ComponentName(ctx, "com.qq667966.surfingallinone.LauncherAlias"),
                                if (hide) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                android.content.pm.PackageManager.DONT_KILL_APP)
                            hideIcon = hide
                            toast(if (hide) "桌面图标已隐藏" else "桌面图标已恢复")
                        } catch (e: Throwable) { toast("设置失败：${e.message ?: e}") }
                    }
                    RowDivider()
                    UnifiedRow(MiuixIcons.GridView, "控制中心快捷方式",
                        "核心开关磁贴 · 下拉控制中心编辑添加「Surfing 开关」，点按启停核心、状态同步",
                        summaryMaxLines = 2,
                        onClick = {
                            if (android.os.Build.VERSION.SDK_INT >= 33) {
                                try {
                                    val sbm = ctx.getSystemService(android.app.StatusBarManager::class.java)
                                    sbm.requestAddTileService(
                                        android.content.ComponentName(ctx, Components.ServiceTile::class.java),
                                        "Surfing 开关",
                                        android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_tile),
                                        java.util.concurrent.Executors.newSingleThreadExecutor(),
                                        java.util.function.Consumer<Int> { result ->
                                            mainHandler.post {
                                                toast(when (result) {
                                                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已添加到控制中心"
                                                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "控制中心已有「Surfing 开关」"
                                                    else -> "未添加，可下拉控制中心编辑手动添加"
                                                })
                                            }
                                        })
                                } catch (e: Throwable) {
                                    toast("添加失败，下拉控制中心编辑手动添加「Surfing 开关」")
                                }
                            } else toast("下拉控制中心编辑，手动添加「Surfing 开关」")
                        }) { Chevron() }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Info, "常驻通知", "通知栏显示状态，可启停/切模式",
                        notifyOn) { on ->
                        if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
                            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                            android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            (ctx as? android.app.Activity)?.requestPermissions(
                                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41)
                            toast("请先允许通知权限，再打开常驻通知")
                            return@UnifiedSwitchRow
                        }
                        notifyOn = on; Store.putBool(ctx, "notify_enabled", on)
                        try {
                            val intent = android.content.Intent(ctx, Components.NotifyService::class.java)
                            if (on) ctx.startForegroundService(intent) else ctx.stopService(intent)
                        } catch (e: Throwable) { toast("通知服务操作失败：${e.message}") }
                    }
                }
            }
            item { SectionLabel("配置覆写 · 原版功能") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    val cs = cfgSet
                    fun stageSet(label: String, key: String, value: Any) {
                        apply(label) { st -> Logic.setExplicitSetting(st, key, value); null }
                        cfgSet = (cs?.deepCopy() ?: Json.Obj()).also { it.put(key, value) }
                    }
                    UnifiedRow(MiuixIcons.Layers, "透明代理方式",
                        if (proxyMethod.isEmpty()) "读取中…（需 root）" else "$proxyMethod · 点按切换，重启服务生效",
                        onClick = {
                            if (proxyMethod.isEmpty()) { toast("未读到当前方式，请先授予 root 后刷新"); return@UnifiedRow }
                            val next = when (proxyMethod) { "TPROXY" -> "REDIRECT"; "REDIRECT" -> "MIXED"; else -> "TPROXY" }
                            runAsync({ Store.setProxyMethod(next) }) { ok, err ->
                                if (err != null) toast(err) else { proxyMethod = next; toast(ok ?: "") }
                            }
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Info, "日志级别",
                        (cs?.s("logLevel")?.ifEmpty { "silent" } ?: "silent") + " · 点按切换，应用生效后写入",
                        onClick = {
                            val order = listOf("silent", "error", "warning", "info", "debug")
                            val cur = cs?.s("logLevel")?.ifEmpty { "silent" } ?: "silent"
                            val next = order[(order.indexOf(cur) + 1) % order.size]
                            stageSet("日志级别 $next", "logLevel", next)
                        }) { Chevron() }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Layers, "TUN 模式", "虚拟网卡接管流量",
                        cs?.b("tunEnable", false) ?: false) { on -> stageSet(if (on) "开启 TUN" else "关闭 TUN", "tunEnable", on) }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Layers, "TUN 协议栈",
                        (cs?.s("tunStack")?.ifEmpty { "gvisor" } ?: "gvisor") + " · 点按切换",
                        onClick = {
                            val order = listOf("system", "gvisor", "mixed")
                            val cur = cs?.s("tunStack")?.ifEmpty { "gvisor" } ?: "gvisor"
                            val next = order[(order.indexOf(cur) + 1) % order.size]
                            stageSet("TUN 协议栈 $next", "tunStack", next)
                        }) { Chevron() }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Community, "IPv6", "允许 IPv6 流量走代理",
                        cs?.b("ipv6", true) ?: true) { on -> stageSet(if (on) "开启 IPv6" else "关闭 IPv6", "ipv6", on) }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Community, "DNS 模式",
                        (cs?.s("dnsMode")?.ifEmpty { "fake-ip" } ?: "fake-ip") + " · 点按切换",
                        onClick = {
                            val cur = cs?.s("dnsMode")?.ifEmpty { "fake-ip" } ?: "fake-ip"
                            val next = if (cur == "fake-ip") "redir-host" else "fake-ip"
                            stageSet("DNS 模式 $next", "dnsMode", next)
                        }) { Chevron() }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Info, "流量嗅探", "sniffer 识别域名",
                        cs?.b("sniffer", true) ?: true) { on -> stageSet(if (on) "开启嗅探" else "关闭嗅探", "sniffer", on) }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Refresh, "TCP 并发", "多 IP 并发拨号",
                        cs?.b("tcpConcurrent", true) ?: true) { on -> stageSet(if (on) "开启 TCP 并发" else "关闭 TCP 并发", "tcpConcurrent", on) }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Refresh, "统一延迟", "测速延迟口径统一",
                        cs?.b("unifiedDelay", true) ?: true) { on -> stageSet(if (on) "开启统一延迟" else "关闭统一延迟", "unifiedDelay", on) }
                    RowDivider()
                    UnifiedRow(MiuixIcons.GridView, "UID 应用断网", "名单内应用直接断网（box.block）",
                        onClick = { showBlock = true }) { Chevron() }
                }
            }
            item { SectionLabel("关于") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
                    UnifiedRow(MiuixIcons.Info,
                        "Surfing All-in-One " + try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (e: Throwable) { "" },
                        "真 Miuix 组件重写 · 规则与共享用户", summaryMaxLines = 2,
                        onClick = {
                            val v = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                                .let { "${it.versionName} (${it.longVersionCode})" } }
                                catch (e: Throwable) { "" }
                            copyText(ctx, "Surfing All-in-One $v"); toast("版本号已复制")
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.GridView, "模块 / 内核",
                        "模块 ${status?.s("moduleVersion", "-") ?: "-"} · 内核 ${status?.s("kernelVersion", "-") ?: "-"}",
                        summaryMaxLines = 2,
                        onClick = {
                            copyText(ctx, "模块 ${status?.s("moduleVersion", "-")} · 内核 ${status?.s("kernelVersion", "-")}")
                            toast("版本已复制")
                        }) { Chevron() }
                    RowDivider()
                    val crashCtx = LocalContext.current
                    UnifiedRow(MiuixIcons.Info, "崩溃日志",
                        Crash.logFile(crashCtx).absolutePath, summaryMaxLines = 2,
                        onClick = {
                            val f = Crash.logFile(crashCtx)
                            if (f.exists() && f.length() > 0) {
                                copyText(crashCtx, try { f.readText() } catch (e: Throwable) { "" })
                                toast("崩溃日志已复制，粘贴发给开发者即可")
                            } else toast("暂无崩溃日志")
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Lock, "数据说明",
                        "规则与用户全局生效，更新订阅自动恢复")
                }
            }
        }
    }
    if (showMainGroup) {
        MainGroupSheet(data, toast, apply) { showMainGroup = false }
    }
    if (showConns) {
        ConnectionsSheet(data, toast) { showConns = false }
    }
    if (showAppFilter) {
        AppFilterSheet(data, toast) { showAppFilter = false }
    }
    if (showWifi) {
        WifiSheet(data, toast) { showWifi = false }
    }
    if (showBackup) {
        BackupSheet(data, toast) { showBackup = false }
    }
    if (showImport) {
        ImportSheet(data, toast) { showImport = false }
    }
    if (showLogs) LogsSheet(data, toast) { showLogs = false }
    if (showBlock) BlockPage(toast) { showBlock = false }
    if (confirmWriteSecret) {
        ConfirmSheet(title = "确认写入 secret",
            body = "确认后暂存，点「应用生效」才真正写入内核。写入后后端面板登录需用新 secret，请先复制保存。未确认前不会改动现有 secret。",
            confirmText = "确认暂存",
            onDismiss = { confirmWriteSecret = false }) {
            apply("secret 已暂存，应用生效后写入") { st -> st.put("secret", secret); null }
            generatedSecret = ""
        }
    }
    if (confirmShowSecret) {
        ConfirmSheet("查看 secret", "secret 将明文显示，确认周围没人看屏幕。", "显示",
            onDismiss = { confirmShowSecret = false }) { secretShown = true }
    }
    if (confirmHotReload) {
        ConfirmSheet("有暂存未应用",
            "热重载会丢弃 ${data.pendingCount} 项暂存更改。保留暂存请取消，先点底部「应用生效」。",
            "丢弃暂存并热重载", onDismiss = { confirmHotReload = false }) {
            discardPending(data) { }
            directApply(data, "已热重载，配置已重新读取") { ok, err -> toast(ok ?: err ?: "") }
        }
    }
}


/** 应用过滤整页（P1）：已装应用列表勾选，手写包名降级高级入口。 */
@Composable
fun AppFilterPage(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf("blacklist") }
    var filterEnabled by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loaded by remember { mutableStateOf(false) }
    var originalCount by remember { mutableIntStateOf(-1) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    var pkgsText by remember { mutableStateOf("") }
    val apps = remember {
        try {
            val pm = ctx.packageManager
            pm.getInstalledApplications(0).map { ai ->
                Triple(ai.packageName, pm.getApplicationLabel(ai).toString(),
                    (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0)
            }.sortedBy { it.second.lowercase() }
        } catch (e: Throwable) { emptyList() }
    }
    LaunchedEffect(Unit) {
        runAsync({ Json.write(Store.loadAppFilter()) }) { ok, err ->
            if (err != null) toast("读取应用过滤失败，已禁止保存防清名单：$err")
            else if (ok != null) {
                loaded = true
                val o = Json.parse(ok) as? Json.Obj
                mode = o?.s("mode")?.ifEmpty { "blacklist" } ?: "blacklist"
                filterEnabled = o?.b("enabled", true) ?: true
                val list = o?.a("packages")?.strs() ?: emptyList()
                selected = list.toSet(); pkgsText = list.joinToString("\n")
                originalCount = list.size
            }
        }
    }
    SecondaryPage("应用过滤", onBack = onDismiss,
        bottomAddText = if (loaded) "暂存保存 · 已选 ${selected.size} 个" else "正在读取…",
        onBottomAdd = {
            if (!loaded) return@SecondaryPage
            val list = (if (advanced) pkgsText.lines().map { it.trim() }
                .filter { it.isNotEmpty() } else selected.toList())
            if (originalCount > 0 && list.isEmpty()) {
                toast("名单原本 $originalCount 个应用，清空保存被拦截（防误清）")
                return@SecondaryPage
            }
            val m = mode
            val en = filterEnabled
            stageOp(data, "应用过滤（${if (en) m else "已关闭"}，${list.size} 个应用）") {
                Store.saveAppFilter(m, list, false, en)
            }
            toast("已暂存：应用过滤，点底部「应用生效」后生效")
            onDismiss()
        }) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            GroupCard {
                UnifiedSwitchRow(MiuixIcons.Layers, "分应用代理总开关",
                    if (filterEnabled) "已开启 · 按下方名单处理" else "已关闭 · 全部应用走代理，名单保留",
                    filterEnabled) { filterEnabled = it }
            }
            Spacer(Modifier.height(10.dp))
            Segmented(listOf("黑名单", "白名单", "核心模式"),
                listOf("blacklist", "whitelist", "core").indexOf(mode).coerceAtLeast(0)) {
                mode = listOf("blacklist", "whitelist", "core")[it]
            }
            Spacer(Modifier.height(8.dp))
            Text(when (mode) {
                "whitelist" -> "白名单：只有勾选的应用走代理"
                "core" -> "核心模式：按模块核心规则处理勾选应用"
                else -> "黑名单：勾选的应用不走代理，其余走代理"
            }, fontSize = 12.5.sp, color = text2Color())
            Spacer(Modifier.height(10.dp))
            SheetSearch(query, { query = it }, "搜索应用", Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("已选 ${selected.size} 个", fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                CompactPill("系统应用", selected = showSystem) { showSystem = !showSystem }
                Spacer(Modifier.width(8.dp))
                CompactPill("高级", selected = advanced) { advanced = !advanced }
            }
        }
        if (advanced) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                TextField(value = pkgsText, onValueChange = { pkgsText = it },
                    label = "包名，一行一个（如 com.tencent.mm）",
                    useLabelAsPlaceholder = true, modifier = Modifier.fillMaxWidth())
            }
        } else {
            val shown = apps.filter { (pkg, label, sys) ->
                (showSystem || !sys || pkg in selected) &&
                    (query.isEmpty() || label.contains(query, true) || pkg.contains(query, true))
            }
            GroupCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).weight(1f)) {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown) { (pkg, label, sys) ->
                        val on = pkg in selected
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .clickable {
                                selected = if (on) selected - pkg else selected + pkg
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pkg + if (sys) " · 系统" else "", fontSize = 12.sp,
                                    color = text2Color(), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Switch(checked = on, onCheckedChange = { v ->
                                selected = if (v) selected + pkg else selected - pkg
                            })
                        }
                    }
                }
            }
        }
    }
}

/** 应用过滤旧弹窗（保留兼容）：模式 + 包名列表。 */
@Composable
fun AppFilterSheet(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf("blacklist") }
    var pkgs by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var originalCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        runAsync({ Json.write(Store.loadAppFilter()) }) { ok, err ->
            if (err != null) toast("读取应用过滤失败，已禁止保存防清名单：$err")
            else if (ok != null) { loaded = true
                val o = Json.parse(ok) as? Json.Obj
                mode = o?.s("mode")?.ifEmpty { "blacklist" } ?: "blacklist"
                pkgs = o?.a("packages")?.strs()?.joinToString("\n") ?: ""
                originalCount = o?.a("packages")?.strs()?.size ?: 0
            }
        }
    }
    AppSheet(show = true, title = "应用过滤", onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)
            .heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
            SheetHint("黑名单不走代理 · 白名单才走代理 · 核心按模块规则")
            Spacer(Modifier.height(10.dp))
            Segmented(listOf("黑名单", "白名单", "核心模式"),
                listOf("blacklist", "whitelist", "core").indexOf(mode).coerceAtLeast(0)) {
                mode = listOf("blacklist", "whitelist", "core")[it]
            }
            Spacer(Modifier.height(12.dp))
            TextField(value = pkgs, onValueChange = { pkgs = it },
                label = if (loaded) "包名，一行一个（如 com.tencent.mm）" else "正在读取…",
                useLabelAsPlaceholder = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                TextButton(text = "暂存保存", modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(), enabled = loaded,
                    onClick = {
                        val list = pkgs.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        if (originalCount > 0 && list.isEmpty()) {
                            toast("名单原本 $originalCount 个应用，清空保存被拦截（防误清）")
                            return@TextButton
                        }
                        val m = mode
                        stageOp(data, "应用过滤（$m，${list.size} 个应用）") {
                            Store.saveAppFilter(m, list)
                        }
                        toast("已暂存：应用过滤，点底部「应用生效」后生效")
                        onDismiss()
                    })
            }
        }
    }
}

/** WiFi SSID/MAC 过滤 + 热点代理，保存先暂存。 */
@Composable
fun WifiSheet(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf<Json.Obj?>(null) }
    var loadError by remember { mutableStateOf("") }
    var reloadTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(reloadTick) {
        loadError = ""
        runAsync({ Json.write(Store.loadWifiFilter()) }) { ok, err ->
            if (err != null) loadError = err
            else v = Json.parse(ok ?: "{}") as? Json.Obj
        }
    }
    AppSheet(show = true, title = "WiFi 过滤", onDismissRequest = onDismiss) {
        val cur = v
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)
            .heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
            if (cur == null && loadError.isNotEmpty()) {
                Card { UnifiedRow(MiuixIcons.Location, "读取 WiFi 过滤失败", loadError) }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SheetHint("检查 box.config 后重试", Modifier.weight(1f))
                    CompactPill("重试") { reloadTick++ }
                }
            } else if (cur == null) {
                Card { UnifiedRow(MiuixIcons.Location, "正在读取 box.config…") }
            } else {
                var ssidOn by remember { mutableStateOf(cur.s("enable_ssid_filter") == "true") }
                var macOn by remember { mutableStateOf(cur.s("enable_mac_filter") == "true") }
                var apOn by remember { mutableStateOf(cur.s("enable_ap_proxy") == "true") }
                var listMode by remember { mutableStateOf(cur.s("use_wifi_list_mode").ifEmpty { "blacklist" }) }
                var blackSsids by remember { mutableStateOf(cur.s("blacklist_wifi_ssids")) }
                var whiteSsids by remember { mutableStateOf(cur.s("whitelist_wifi_ssids")) }
                var blackMacs by remember { mutableStateOf(cur.s("blacklist_wifi_macs")) }
                var whiteMacs by remember { mutableStateOf(cur.s("whitelist_wifi_macs")) }
                Card {
                    UnifiedSwitchRow(MiuixIcons.Location, "SSID 过滤",
                        "连上指定 WiFi 时按名单处理", ssidOn) { ssidOn = it }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Lock, "MAC 过滤",
                        "按热点设备 MAC 处理", macOn) { macOn = it }
                    RowDivider()
                    UnifiedSwitchRow(MiuixIcons.Community, "热点代理",
                        "热点设备流量走代理", apOn) { apOn = it }
                }
                Spacer(Modifier.height(12.dp))
                Segmented(listOf("黑名单", "白名单"),
                    if (listMode == "whitelist") 1 else 0) {
                    listMode = if (it == 1) "whitelist" else "blacklist"
                }
                Spacer(Modifier.height(12.dp))
                TextField(value = blackSsids, onValueChange = { blackSsids = it },
                    label = "黑名单 SSID（逗号分隔）", useLabelAsPlaceholder = true,
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                TextField(value = whiteSsids, onValueChange = { whiteSsids = it },
                    label = "白名单 SSID（逗号分隔）", useLabelAsPlaceholder = true,
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                TextField(value = blackMacs, onValueChange = { blackMacs = it },
                    label = "黑名单 MAC（逗号分隔）", useLabelAsPlaceholder = true,
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                TextField(value = whiteMacs, onValueChange = { whiteMacs = it },
                    label = "白名单 MAC（逗号分隔）", useLabelAsPlaceholder = true,
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    TextButton(text = "暂存保存", modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        onClick = {
                            val o = Json.Obj()
                            o.put("enable_ssid_filter", ssidOn.toString())
                            o.put("enable_mac_filter", macOn.toString())
                            o.put("use_wifi_list_mode", listMode)
                            o.put("blacklist_wifi_ssids", blackSsids)
                            o.put("whitelist_wifi_ssids", whiteSsids)
                            o.put("blacklist_wifi_macs", blackMacs)
                            o.put("whitelist_wifi_macs", whiteMacs)
                            o.put("enable_ap_proxy", apOn.toString())
                            stageOp(data, "WiFi 过滤") { Store.saveWifiFilter(o) }
                            toast("已暂存：WiFi 过滤，点底部「应用生效」后生效")
                            onDismiss()
                        })
                }
            }
        }
    }
}

/** 配置备份/恢复：备份立即执行，恢复先暂存。 */
@Composable
fun BackupSheet(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    var backups by remember { mutableStateOf<List<Json.Obj>?>(null) }
    var confirmRestore by remember { mutableStateOf<String?>(null) }
    var confirmDeleteBackup by remember { mutableStateOf<String?>(null) }
    fun reload() {
        runAsync({
            val arr = Json.Arr(); Store.listBackupInfos().forEach { arr.add(it) }
            Json.write(arr)
        }) { ok, err ->
            backups = if (err != null) emptyList()
                else (Json.parse(ok ?: "[]") as? Json.Arr)?.objs() ?: emptyList()
            if (err != null) toast("读取备份失败：$err")
        }
    }
    LaunchedEffect(Unit) { reload() }
    SecondaryPage("配置备份", onBack = onDismiss) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(bottom = 16.dp)
            .verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SheetHint("备份当前 config.yaml", Modifier.weight(1f))
                CompactPill("立即备份") {
                    runAsync({ Store.backupNow() }) { ok, err ->
                        toast(ok ?: err ?: ""); reload()
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val list = backups
            when {
                list == null -> Card { UnifiedRow(MiuixIcons.Layers, "正在读取备份…") }
                list.isEmpty() -> Card { UnifiedRow(MiuixIcons.Layers, "暂无备份",
                    "点右上立即备份创建第一份") }
                else -> Card {
                    list.forEachIndexed { pos, info ->
                        val name = info.s("name")
                        if (pos > 0) RowDivider()
                        UnifiedRow(MiuixIcons.Layers, name,
                            "${info.s("dateText")} · ${info.s("sizeText")} · 点按恢复",
                            onClick = { confirmRestore = name }) {
                            Box(Modifier.size(38.dp).clip(CircleShape)
                                .clickable { confirmDeleteBackup = name },
                                contentAlignment = Alignment.Center) {
                                Icon(MiuixIcons.Delete, "删除备份",
                                    modifier = Modifier.size(19.dp), tint = text2Color())
                            }
                        }
                    }
                }
            }
        }
    }
    confirmRestore?.let { name ->
        ConfirmSheet("恢复备份",
            "恢复「$name」将覆写当前 config.yaml" +
                if (data.pendingCount > 0) "，且有 ${data.pendingCount} 项暂存，应用时暂存会先被覆盖丢弃" else "",
            "暂存恢复", onDismiss = { confirmRestore = null }) {
            if (data.pendingCount > 0) discardPending(data) { }
            stageOp(data, "恢复备份 $name") { Store.restoreBackup(name) }
            toast("已暂存：恢复备份 $name，点底部「应用生效」后生效")
            onDismiss()
        }
    }
    confirmDeleteBackup?.let { name ->
        ConfirmSheet("删除备份", "删除备份「$name」，删了找不回。", "删除",
            onDismiss = { confirmDeleteBackup = null }) {
            runAsync({ Store.deleteBackup(name) }) { ok, err -> toast(ok ?: err ?: ""); reload() }
        }
    }
}

/** YAML 导入/覆写：链接先暂存，应用时下载校验备份后覆写。 */
@Composable
fun ImportSheet(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf("") }
    var confirmImport by remember { mutableStateOf(false) }
    AppSheet(show = true, title = "YAML 导入 / 覆写", onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            SheetHint("下载 YAML 覆写配置 · 校验并自动备份" +
                if (data.pendingCount > 0) " · 将丢弃 ${data.pendingCount} 项暂存" else "")
            Spacer(Modifier.height(12.dp))
            TextField(value = url, onValueChange = { url = it },
                label = "YAML 配置链接", useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                TextButton(text = "暂存导入", modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    enabled = url.trim().matches(Regex("^https?://[^\\s\"']+$")),
                    onClick = { confirmImport = true })
            }
        }
    }
    if (confirmImport) ConfirmSheet("YAML 覆写确认",
        "将用该链接的 YAML 覆写当前 config.yaml（自动备份原配置、校验通过才生效）" +
            if (data.pendingCount > 0) "，并丢弃 ${data.pendingCount} 项暂存" else "",
        "暂存覆写", onDismiss = { confirmImport = false }) {
        val u = url.trim()
        if (data.pendingCount > 0) discardPending(data) { }
        stageOp(data, "YAML 导入覆写") { Store.importYamlUrl(u) }
        toast("已暂存：YAML 导入，点底部「应用生效」后下载校验覆写")
        onDismiss()
    }
}

/** 代理（v3.5.1 老大纠正）：成员与模板同名重复，合并一处；
 *  节点列表独立一段保留，不再埋进策略组胶囊末尾。
 *  顶部两段：策略 / 节点。策略内同名只出现一次（策略组 ∪ 规则集
 *  模板去重），点开同一详情里选成员节点 + 改规则集处理方式。 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MainGroupSheet(data: AppData, toast: (String) -> Unit,
                   apply: (String, (Json.Obj) -> String?) -> Unit,
                   onDismiss: () -> Unit) {
    val mainGroup = data.mainGroup
    val groups = remember(data.groups, mainGroup) {
        val gs = data.groups.filter {
            it.isNotEmpty() && !it.startsWith("SurfingWebUI-") &&
                !it.equals("GLOBAL", true)
        }
        if (mainGroup in gs) listOf(mainGroup) + gs.filter { it != mainGroup } else gs
    }
    // 计数口径（老大纠正）：策略只算真策略组，规则集不混入列表计数；
    // 规则集按 target 合并进对应策略组详情（如 DouYin_域 -> 抖音），
    // 无对应组的规则集仍在规则页「管理模板」。
    val unified = groups
    var query by remember { mutableStateOf("") }
    var nodeQuery by remember { mutableStateOf("") }
    var switchingTo by remember { mutableStateOf("") }
    var testingGroup by remember { mutableStateOf("") }
    var localDelays by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val uiCtx = LocalContext.current
    val uiPrefs = remember { uiCtx.getSharedPreferences("surfing_ui", Context.MODE_PRIVATE) }
    var memberGrid by remember { mutableStateOf(uiPrefs.getBoolean("proxy_member_grid", true)) }
    var proxyTab by remember { mutableStateOf(0) } // 0策略(成员+模板合并) 1节点(独立)
    var selected by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = selected != null) { selected = null }
    AppSheet(show = true, title = "代理",
        onDismissRequest = onDismiss,
        endAction = {
            IconButton(onClick = onDismiss) {
                Icon(MiuixIcons.Close, contentDescription = "关闭",
                    modifier = Modifier.size(20.dp))
            }
        }) {
        Column(Modifier.fillMaxWidth().heightIn(min = 620.dp)
            .padding(horizontal = 4.dp).padding(bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(surface2Color()).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("策略 · ${groups.size} 组", "节点 · ${data.allNodes.size}")
                    .forEachIndexed { i, label ->
                        val isSel = proxyTab == i
                        val bg by animateColorAsState(
                            if (isSel) accentColor() else Color.Transparent,
                            tween(240, easing = FastOutSlowInEasing), label = "proxyTabBg")
                        val segScale by animateFloatAsState(if (isSel) 1f else 0.97f,
                            tween(240, easing = FastOutSlowInEasing), label = "proxySegScale")
                        Box(Modifier.weight(1f).scale(segScale)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .background(bg).clickable { proxyTab = i; selected = null }
                            .padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 14.5.sp, maxLines = 1,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else text2Color())
                        }
                    }
            }
            Spacer(Modifier.height(6.dp))
            Text(if (proxyTab == 0) "真策略组 ${groups.size} 个 · 对应规则集合并进组内，点开一起改"
                 else "全部真实节点 · 测速优选 / 点选固定",
                fontSize = 11.5.sp, color = text2Color(), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (proxyTab == 0)
                    SheetSearch(query, { query = it }, "搜索策略 / 规则集",
                        Modifier.weight(1f), height = 42.dp)
                else
                    SheetSearch(nodeQuery, { nodeQuery = it }, "搜索节点",
                        Modifier.weight(1f), height = 42.dp)
                if (proxyTab == 0 && selected != null) {
                    Spacer(Modifier.width(8.dp))
                    Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(surface2Color()).padding(3.dp)) {
                        listOf(true to "网格", false to "列表").forEach { (grid, label) ->
                            val gBg by animateColorAsState(
                                if (memberGrid == grid) accentSoft() else Color.Transparent,
                                tween(200), label = "gridBg")
                            Box(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
                                .background(gBg)
                                .clickable {
                                    memberGrid = grid
                                    uiPrefs.edit().putBoolean("proxy_member_grid", grid).apply()
                                }
                                .padding(horizontal = 9.dp, vertical = 7.dp)) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = if (memberGrid == grid) accentColor() else text2Color())
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            AnimatedContent(targetState = proxyTab, label = "proxySeg",
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 4 } +
                        fadeIn(tween(280))) togetherWith
                        (slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -dir * it / 4 } +
                            fadeOut(tween(200)))
                }) { tab ->
            Column(Modifier.fillMaxWidth()) {
            if (tab == 1) {
                // 节点独立段：完整节点列表，不与策略混排
                AllNodesContent(data, toast, embedded = true, externalQuery = nodeQuery)
                return@Column
            }
            AnimatedContent(targetState = selected, label = "proxyDetail",
                transitionSpec = {
                    val dir = if (targetState != null) 1 else -1
                    (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 4 } +
                        fadeIn(tween(280))) togetherWith
                        (slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -dir * it / 4 } +
                            fadeOut(tween(200)))
                }) { sel ->
            Column(Modifier.fillMaxWidth()) {
            if (sel == null) {
                // 合并列表：同名一次，副字同时交代成员当前走 + 规则集处理
                val shown = unified.filter {
                    query.isEmpty() || it.contains(query, true) ||
                        (data.groupMembers[it]?.any { m -> m.contains(query, true) } == true)
                }
                if (shown.isEmpty()) {
                    GroupCard { UnifiedRow(MiuixIcons.Link,
                        if (query.isEmpty()) "未探测到策略组" else "没有匹配「$query」",
                        if (query.isEmpty()) "先更新订阅再回来切换" else "换个关键词试试") }
                } else {
                    GroupCard(Modifier.fillMaxWidth()) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
                            itemsIndexed(shown) { idx, name ->
                                val hasGroup = name in groups
                                val tpl = data.existingTemplates.firstOrNull { it.s("name") == name || it.s("target") == name }
                                val tplCount = data.existingTemplates.count {
                                    it.s("name") == name || it.s("target") == name }
                                val override = if (tpl == null || name == "自定义规则") null
                                    else data.rules.firstOrNull {
                                        it.s("kind") == "existing" && it.s("name") == tpl.s("name") &&
                                            it.b("enabled", true) }
                                val now = data.groupNow[name] ?: ""
                                val delay = localDelays[now] ?: data.groupDelay[now]
                                    ?: localDelays[name] ?: data.groupDelay[name]
                                val parts = mutableListOf<String>()
                                if (hasGroup) parts.add("当前走 " + now.ifEmpty { "未知" })
                                if (tpl != null) parts.add("规则集 ${tplCount} 条" +
                                    if (name == "自定义规则") " · 已锁定" else "")
                                if (idx > 0) Box(Modifier.fillMaxWidth()
                                    .padding(start = 14.dp, end = 10.dp).height(1.dp)
                                    .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.06f)))
                                // vc53 列表拓宽：去大图标底座，文本占满，右侧只留延迟+箭头
                                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp)
                                    .background(if (name == mainGroup) accentSoft() else Color.Transparent)
                                    .clickable { selected = name }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.width(4.dp).height(34.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                        .background(if (name == mainGroup) accentColor()
                                            else MiuixTheme.colorScheme.onBackground.copy(alpha = 0.12f)))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(name, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(parts.joinToString(" · "), fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium, color = text2Color(),
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (hasGroup) { DelayPill(delay); Spacer(Modifier.width(4.dp)) }
                                    Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.38f))
                                }
                            }
                        }
                    }
                }
                return@Column
            }
            // 详情：成员选择 + 规则集处理同一处
            val group = sel
            val hasGroup = group in groups
            val hasTpl = data.existingTemplates.any { it.s("name") == group || it.s("target") == group }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconActionButton(MiuixIcons.Back, "返回策略列表") { selected = null }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(group, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(when {
                        hasGroup && hasTpl -> "选成员节点 · 改规则集处理"
                        hasGroup -> "选成员节点"
                        else -> "改规则集处理"
                    }, fontSize = 11.5.sp, color = text2Color(), maxLines = 1)
                }
                if (hasGroup) IconActionButton(MiuixIcons.Refresh, "测速当前组",
                    enabled = testingGroup.isEmpty() &&
                        (data.groupMembers[group]?.isNotEmpty() == true)) {
                    testingGroup = group
                    runAsync({ Store.groupDelayTest(group) }) { ok, err ->
                        testingGroup = ""
                        if (err != null) toast(err)
                        else {
                            val r = try { Json.parseObj(ok ?: "{}") }
                                catch (e: Throwable) { Json.Obj() }
                            val map = r.entries.mapNotNull { (k, v) ->
                                (v as? Number)?.let { k to it.toInt() }
                            }.toMap()
                            localDelays = localDelays + map
                            data.groupDelay = data.groupDelay + map
                            toast("「$group」测速完成 ${map.size} 个成员")
                            refreshAll(data)
                        }
                    }
                }
            }
            if (hasGroup) {
                val members = data.groupMembers[group] ?: emptyList()
                val current = data.groupNow[group] ?: ""
                Spacer(Modifier.height(8.dp))
                Text("「$group」当前走 ${current.ifEmpty { "未知" }}" +
                    if (data.delayStamp.isNotEmpty()) " · ${data.delayStamp}" else "",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = text2Color(),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                if (members.isEmpty()) {
                    GroupCard { UnifiedRow(MiuixIcons.Link, "读不到组内成员",
                        "控制器不通或服务未运行，启动服务后刷新再试") }
                } else {
                    val filtered = members.filter {
                        query.isEmpty() || it.contains(query, true) ||
                            group.contains(query, true)
                    }.sortedBy { localDelays[it] ?: data.groupDelay[it] ?: Int.MAX_VALUE }
                    val rawType = data.groupTypes[group]?.substringBefore(" /") ?: ""
                    if (rawType.isNotEmpty() && rawType != "Selector") {
                        Text("「$group」是 ${typeLabel(rawType)} 自动组 · 点成员不能固定",
                            fontSize = 12.5.sp, color = warnColor(),
                            fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 10.dp))
                    }
                    val onMember: (String) -> Unit = { member ->
                        if (data.groupTypes[group]?.startsWith("Selector") != true) {
                            toast("「$group」是自动组，点成员不能固定；要固定请切到可手动选的策略组")
                        } else if (member != current && switchingTo.isEmpty()) {
                            switchingTo = member
                            runAsync({ Store.switchNode(group, member) }) { ok, err ->
                                switchingTo = ""
                                if (err != null) toast(err)
                                else {
                                    data.groupNow = data.groupNow + (group to member)
                                    toast(ok ?: "已切换")
                                    refreshAll(data)
                                }
                            }
                        }
                    }
                    val memberMax = if (hasTpl) 230.dp else 480.dp
                    if (memberGrid) {
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = memberMax),
                    ) {
                        gridItems(filtered) { member ->
                            val delay = localDelays[member] ?: data.groupDelay[member]
                            val isCur = member == current
                            Column(
                                Modifier.height(92.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                                    .background(if (isCur) accentSoft()
                                        else MiuixTheme.colorScheme.surface)
                                    .then(if (isCur) Modifier.border(
                                        2.dp, accentColor(),
                                        androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                                        else Modifier)
                                    .clickable { onMember(member) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text((if (isCur) "✓ " else "") + member,
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = MiuixTheme.colorScheme.onBackground,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(3.dp))
                                Text(typeLabel(data.groupTypes[member]?.substringBefore(" /") ?: "").ifEmpty { "节点" },
                                    fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                                    color = text2Color(), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCur) Text("当前", fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold, color = accentColor())
                                    Spacer(Modifier.weight(1f))
                                    if (switchingTo == member) DelayPill(null, "切换中")
                                    else DelayPill(delay)
                                }
                            }
                        }
                    }
                    } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = memberMax)) {
                        items(filtered) { member ->
                            val delay = localDelays[member] ?: data.groupDelay[member]
                            val isCur = member == current
                            Row(Modifier.fillMaxWidth().height(58.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .background(if (isCur) accentSoft()
                                    else MiuixTheme.colorScheme.surface)
                                .then(if (isCur) Modifier.border(2.dp, accentColor(),
                                    androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                    else Modifier)
                                .clickable { onMember(member) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text((if (isCur) "✓ " else "") + member,
                                        fontSize = 14.5.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(typeLabel(data.groupTypes[member]?.substringBefore(" /") ?: "").ifEmpty { "节点" } +
                                        if (isCur) " · 当前" else "",
                                        fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                                        color = text2Color(), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(10.dp))
                                if (switchingTo == member) DelayPill(null, "切换中")
                                else DelayPill(delay)
                            }
                        }
                    }
                    }
                }
            }
            if (hasTpl) {
                Spacer(Modifier.height(14.dp))
                Text("规则集处理", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = text2Color(), maxLines = 1)
                Spacer(Modifier.height(8.dp))
                TemplatesContent(data, apply, embedded = true,
                    externalQuery = group, exactName = group, maxListHeight = 170)
            }
            } // detail Column
            } // detail AnimatedContent
            } // tab Column
            } // tab AnimatedContent
        }
    }
}


// ---------------- subscriptions page ----------------

fun typeLabel(t: String): String = when (t) {
    "URLTest" -> "延迟最低"; "LoadBalance" -> "负载均衡"
    "Fallback" -> "故障转移"; "Direct" -> "直连"; "Selector" -> "手动选择"
    "Reject" -> "拒绝"; "RejectDrop" -> "拒绝丢弃"; else -> t
}
fun intervalLabel(sec: Double): String = when {
    sec <= 0 -> "24 小时"
    sec < 3600 -> "${(sec / 60).toInt()} 分钟"
    sec < 86400 -> "${(sec / 3600).toInt()} 小时"
    else -> "${(sec / 86400).toInt()} 天"
}
val INTERVAL_OPTIONS = listOf(0.0, 1800.0, 3600.0, 21600.0, 43200.0, 86400.0, 259200.0)

@Composable
fun SubscriptionsContent(
    data: AppData,
    toast: (String) -> Unit,
    apply: (String, (Json.Obj) -> String?) -> Unit,
    onAdd: () -> Unit, onEditAdded: (Int) -> Unit,
) {
    var editExisting by remember { mutableStateOf<String?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    BackHandler(enabled = showImport || showBackup) {
        if (showImport) showImport = false else showBackup = false
    }
    fun infoSummary(name: String, intervalSec: Double = 86400.0): String {
        val info = data.providerInfo[name]
        if (info == null) return "节点数未知（控制器不通或未更新）"
        val iv = if (intervalSec <= 0) 86400.0 else intervalSec
        var next = ""
        try {
            val odt = java.time.OffsetDateTime.parse(info.second)
            next = " · 下次 " + odt.plusSeconds(iv.toLong())
                .atZoneSameInstant(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        } catch (e: Throwable) { }
        return "${info.first}节点 · ${formatUpdatedAt(info.second)} · 每" + intervalLabel(iv) + next
    }
    var refreshingOne by remember { mutableStateOf("") }
    fun refreshOne(name: String) {
        if (refreshingOne.isNotEmpty()) return
        refreshingOne = name
        runAsync({ Store.refreshSubscription(name) }) { ok, err ->
            refreshingOne = ""; toast(ok ?: err ?: ""); refreshAll(data)
        }
    }
    fun maskUrl(url: String): String =
        url.replace(Regex("^https?://([^/]+).*"), "$1")

    LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                var refreshingAll by remember { mutableStateOf(false) }
                var refreshProgress by remember { mutableStateOf("") }
                GroupCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    UnifiedRow(MiuixIcons.Refresh,
                        if (refreshingAll) "正在刷新全部订阅…" else "一键刷新全部订阅",
                        refreshProgress.ifEmpty { "逐条拉取并读回节点数" },
                        onClick = {
                            if (refreshingAll) return@UnifiedRow
                            refreshingAll = true
                            val names = data.existingSubs.map { it.s("name") } +
                                data.addedSubs.filter { it.b("enabled", true) }.map { it.s("name") }
                            refreshProgress = "共 ${names.size} 条，逐条刷新中…"
                            runAsync({
                                val notes = mutableListOf<String>()
                                names.forEachIndexed { i, n ->
                                    mainHandler.post {
                                        refreshProgress = "刷新中 ${i + 1}/${names.size} · $n"
                                    }
                                    try { notes.add(Store.refreshSubscription(n)) }
                                    catch (e: Throwable) { notes.add("「$n」失败：${e.message}") }
                                }
                                notes.joinToString("；")
                            }) { ok, err ->
                                refreshingAll = false; refreshProgress = ""
                                toast(ok ?: err ?: ""); refreshAll(data)
                            }
                        }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Download, "YAML 导入 / 覆写",
                        "原配置自动备份", onClick = { showImport = true }) { Chevron() }
                    RowDivider()
                    UnifiedRow(MiuixIcons.Layers, "配置备份 / 恢复",
                        "备份与恢复 config.yaml", onClick = { showBackup = true }) { Chevron() }
                }
            }
            item { SectionLabel("订阅管理 · 配置槽位 ${data.existingSubs.size} 条") }
            item {
                GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    when {
                        data.loading -> UnifiedRow(MiuixIcons.Download, "正在读取配置…")
                        data.templatesError.isNotEmpty() ->
                            UnifiedRow(MiuixIcons.Download, "读取配置失败", data.templatesError)
                        data.existingSubs.isEmpty() ->
                            UnifiedRow(MiuixIcons.Download, "配置里没有订阅槽位",
                                "点底部按钮添加订阅")
                        else -> data.existingSubs.forEachIndexed { i, sub ->
                            if (i > 0) RowDivider()
                            // 订阅行：链接截断一行
                            UnifiedRow(MiuixIcons.Download, sub.s("name"),
                                infoSummary(sub.s("name"), sub.d("interval", 0.0)),
                                onClick = { editExisting = sub.s("name") }) {
                                IconActionButton(MiuixIcons.Refresh,
                                    "刷新 ${sub.s("name")}",
                                    enabled = refreshingOne.isEmpty()) { refreshOne(sub.s("name")) }
                                Spacer(Modifier.width(6.dp)); Chevron()
                            }
                        }
                    }
                }
            }
            if (data.addedSubs.isNotEmpty()) {
                item { SectionLabel("我添加的订阅 · ${data.addedSubs.size} 条") }
            item {
                    GroupCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                        data.addedSubs.forEachIndexed { index, sub ->
                            if (index > 0) RowDivider()
                            UnifiedRow(MiuixIcons.Download, sub.s("name"),
                                infoSummary(sub.s("name"), sub.d("interval", 86400.0)),
                                onClick = { onEditAdded(index) }) {
                                IconActionButton(MiuixIcons.Refresh,
                                    "刷新 ${sub.s("name")}",
                                    enabled = refreshingOne.isEmpty()) { refreshOne(sub.s("name")) }
                                Spacer(Modifier.width(6.dp)); Chevron()
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
    }

    if (showImport) ImportSheet(data, toast) { showImport = false }
    if (showBackup) BackupSheet(data, toast) { showBackup = false }
    val editing = data.existingSubs.firstOrNull { it.s("name") == editExisting }
    if (editing != null) {
        ExistingSubSheet(data, editing, toast, onDismiss = { editExisting = null })
    }
}

@Composable
fun ExistingSubSheet(
    data: AppData, sub: Json.Obj,
    toast: (String) -> Unit, onDismiss: () -> Unit,
) {
    var url by remember(sub.s("name")) { mutableStateOf(sub.s("url")) }
    var interval by remember(sub.s("name")) { mutableStateOf(sub.d("interval", 0.0)) }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    AppSheet(show = true, title = sub.s("name"), onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)
                .heightIn(max = 600.dp).verticalScroll(rememberScrollState())
        ) {
            TextField(value = url, onValueChange = { url = it },
                label = "订阅链接", useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            SheetHint("自动更新间隔")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(INTERVAL_OPTIONS) { opt ->
                    CompactPill(intervalLabel(opt), selected = interval == opt) { interval = opt }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CompactPill(if (busy) "处理中…" else "刷新更新", enabled = !busy) {
                        busy = true
                        runAsync({ Store.refreshSubscription(sub.s("name")) }) { ok, err ->
                            busy = false
                            toast(ok ?: err ?: "")
                            if (err == null) refreshAll(data)
                        }
                }
                Spacer(Modifier.weight(1f))
                TextButton(text = "暂存保存", modifier = Modifier.width(140.dp),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    enabled = !busy && url.matches(Regex("^https?://[^\\s\"']+$")),
                    onClick = {
                        val name = sub.s("name"); val u = url.trim()
                        stageOp(data, "订阅「$name」链接修改") {
                            val note = Store.editExistingSubscription(name, u, false, interval.toLong())
                            "订阅「$name」链接已保存（$note）"
                        }
                        toast("已暂存：订阅「$name」链接修改，点底部「应用生效」后生效")
                        onDismiss()
                    })
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                CompactPill("暂存删除", enabled = !busy, danger = true) { confirmDelete = true }
                if (confirmDelete) {
                    ConfirmSheet("删除订阅",
                        "删除启用中的订阅「${sub.s("name")}」后其节点将消失，策略组可能落到其他组。",
                        "暂存删除", onDismiss = { confirmDelete = false }) {
                        val name = sub.s("name")
                        stageOp(data, "删除订阅「$name」") {
                            val note = Store.editExistingSubscription(name, "", true)
                            "订阅「$name」已删除（$note）"
                        }
                        toast("已暂存：删除订阅「$name」，点底部「应用生效」后生效")
                        onDismiss()
                        }
                    }
            }
        }
    }
}

@Composable
fun AddedSubSheet(
    data: AppData, index: Int,
    toast: (String) -> Unit,
    initialUrl: String = "",
    onDismiss: () -> Unit,
    onSave: (String, (Json.Obj) -> String?) -> Unit,
) {
    val editing = if (index >= 0) data.addedSubs.getOrNull(index) else null
    var name by remember { mutableStateOf(editing?.s("name") ?: "") }
    var url by remember { mutableStateOf(editing?.s("url") ?: initialUrl) }
    var confirmDelete by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(editing?.b("enabled", true) ?: true) }
    var interval by remember { mutableStateOf(editing?.d("interval", 86400.0) ?: 86400.0) }
    AppSheet(show = true,
        title = if (index >= 0) editing?.s("name") ?: "编辑订阅" else "添加订阅",
        onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)
                .heightIn(max = 600.dp).verticalScroll(rememberScrollState())
        ) {
            TextField(value = name, onValueChange = { name = it },
                label = "订阅名", useLabelAsPlaceholder = true, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            TextField(value = url, onValueChange = { url = it },
                label = "订阅链接", useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth())
            val clipCtx = LocalContext.current
            Spacer(Modifier.height(8.dp))
            CompactPill("从剪贴板识别链接") {
                val cm = clipCtx.getSystemService(Context.CLIPBOARD_SERVICE)
                    as? android.content.ClipboardManager
                val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(clipCtx)?.toString() ?: ""
                val m = Regex("https?://[^\\s\"']+").find(text)
                if (m != null) { url = m.value; toast("已识别剪贴板链接") }
                else toast("剪贴板里没有 http 链接")
            }
            Spacer(Modifier.height(8.dp))
            Card { UnifiedSwitchRow(MiuixIcons.Download, "启用此订阅",
                "编辑不会强制启用", enabled) { enabled = it } }
            Spacer(Modifier.height(8.dp))
            SheetHint("自动更新间隔")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(INTERVAL_OPTIONS.filter { it > 0 }) { opt ->
                    CompactPill(intervalLabel(opt), selected = interval == opt) { interval = opt }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (index >= 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CompactPill("刷新更新") {
                            runAsync({ Store.refreshSubscription(editing?.s("name") ?: name) }) { ok, err ->
                                toast(ok ?: err ?: "")
                                if (err == null) refreshAll(data)
                            }
                    }
                    Spacer(Modifier.width(10.dp))
                    CompactPill("删除订阅", danger = true) { confirmDelete = true }
                    if (confirmDelete) {
                        ConfirmSheet("删除订阅",
                            "删除订阅「${editing?.s("name") ?: name}」后其节点将消失。",
                            "删除", onDismiss = { confirmDelete = false }) {
                            onSave("订阅已删除") { st ->
                                if (index in 0 until st.a("subscriptions").size) {
                                    st.a("subscriptions").removeAt(index); null
                                } else "订阅已变化，请刷新"
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                TextButton(text = "暂存保存", modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        onSave(if (index >= 0) "订阅已保存" else "订阅已添加") { st ->
                            val sub = Json.Obj()
                            sub.put("name", name.trim()); sub.put("url", url.trim())
                            sub.put("interval", interval)
                            sub.put("enabled", enabled)
                            val others = st.a("subscriptions").objs()
                                .filterIndexed { i, _ -> i != index }
                            val err = Logic.validateSubscription(sub, others,
                                data.existingSubs.map { it.s("name") })
                            if (err.isNotEmpty()) err
                            else {
                                if (index >= 0) {
                                    if (index >= st.a("subscriptions").size)
                                        return@onSave "订阅已变化，请刷新"
                                    st.a("subscriptions")[index] = Logic.migrateSubscription(sub)
                                } else st.a("subscriptions").add(Logic.migrateSubscription(sub))
                                null
                            }
                        }
                    })
            }
        }
    }
}

@Composable
fun ConnectionsSheet(data: AppData, toast: (String) -> Unit, onDismiss: () -> Unit) {
    var conns by remember { mutableStateOf(data.connections) }
    // v3.6.0 已关闭连接：内核 /connections 只给活跃连接，已关闭靠两次
    // 快照差集本地留存（id 消失即已关闭），最多 200 条，标注关闭时刻。
    var closedConns by remember { mutableStateOf(data.closedConnections) }
    var showClosed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var reloadGen by remember { mutableIntStateOf(0) }
    fun reload() {
        if (loading) return
        loading = true
        val gen = ++reloadGen
        runAsync({
            val root = Root.api("GET", "/connections", null)
            Json.write(root)
        }) { ok, err ->
            if (gen != reloadGen) return@runAsync
            loading = false
            if (err != null) toast("获取连接失败：$err")
            else if (ok != null) {
                val root = Json.parse(ok) as? Json.Obj
                val fresh = root?.a("connections")?.objs() ?: emptyList()
                val freshIds = fresh.map { it.s("id") }.toSet()
                val nowText = java.text.SimpleDateFormat("HH:mm:ss",
                    java.util.Locale.CHINA).format(java.util.Date())
                val newlyClosed = conns.filter { it.s("id") !in freshIds }
                    .map { it to nowText }
                if (newlyClosed.isNotEmpty()) {
                    val known = closedConns.map { it.first.s("id") }.toSet()
                    closedConns = (newlyClosed.filter { it.first.s("id") !in known } +
                        closedConns).take(200)
                    data.closedConnections = closedConns
                }
                conns = fresh
                data.connections = conns; data.connCount = conns.size
            }
        }
    }
    var detail by remember { mutableStateOf<Pair<Json.Obj, String?>?>(null) }
    var addRuleHost by remember { mutableStateOf<String?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    var connQuery by remember { mutableStateOf("") }
    var connFilter by remember { mutableStateOf("全部") }
    var sortByTraffic by remember { mutableStateOf(true) }
    var sortTouched by remember { mutableStateOf(false) }
    var byProcess by remember { mutableStateOf(false) }
    var autoRefresh by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { reload() }
    LaunchedEffect(autoRefresh) {
        while (autoRefresh) { delay(1000); reload() }
    }
    fun connKind(c: Json.Obj): String {
        val chains = c.a("chains")?.strs() ?: emptyList()
        val leaf = chains.firstOrNull() ?: ""
        val rule = c.s("rule")
        return when {
            leaf.contains("REJECT", true) || leaf.contains("拒绝") ||
                leaf.contains("禁止") || rule.contains("REJECT", true) -> "拒绝"
            leaf.equals("DIRECT", true) || leaf.contains("直连") ||
                chains.any { it.contains("本地直连") } ||
                rule.equals("DIRECT", true) -> "直连"
            else -> "代理"
        }
    }
    fun processOf(c: Json.Obj): String {
        val md = c.o("metadata")
        return (md?.s("process") ?: "").ifEmpty {
            (md?.s("processPath") ?: "").substringAfterLast("/")
        }.ifEmpty { "未知进程" }
    }
    val allShown: List<Pair<Json.Obj, String?>> =
        conns.map { it to null } +
            if (showClosed) closedConns.map { it.first to it.second } else emptyList()
    val connCounts = conns.groupingBy { connKind(it) }.eachCount()
    val shownConns = allShown.filter { (c, closedAt) ->
        val md = c.o("metadata")
        (connFilter == "全部" || connKind(c) == connFilter) &&
            (connQuery.isEmpty() || (md?.s("host") ?: "").contains(connQuery, true) ||
                (md?.s("destinationIP") ?: "").contains(connQuery) ||
                processOf(c).contains(connQuery, true) ||
                (c.a("chains")?.strs()?.joinToString() ?: "").contains(connQuery, true))
    }.let { list ->
        if (sortByTraffic) list.sortedByDescending {
            it.first.d("upload", 0.0) + it.first.d("download", 0.0) }
        else list.sortedBy { it.first.s("start") }
    }
    val grouped: List<Pair<String, List<Pair<Json.Obj, String?>>>> =
        if (byProcess) shownConns.groupBy { processOf(it.first) }
            .entries.sortedByDescending { e ->
                e.value.sumOf { it.first.d("upload", 0.0) + it.first.d("download", 0.0) } }
            .map { it.key to it.value }
        else listOf("" to shownConns)

    @Composable
    fun ConnRow(c: Json.Obj, closedAt: String?) {
        val md = c.o("metadata")
        val host = md?.s("host")?.ifEmpty { md.s("destinationIP") } ?: ""
        val chains = c.a("chains")?.strs()?.joinToString(" → ") ?: ""
        val user = md?.s("inboundUser") ?: ""
        val kind = connKind(c)
        val kindColor = when (kind) {
            "直连" -> okColor(); "拒绝" -> badColor(); else -> accentColor()
        }
        // vc53 连接行重排：左状态轨、主机一行、链路一行、右流量+圆形断开。
        // 不再每行堆大 TCP 盒和红色大胶囊，扫读优先。
        Row(Modifier.fillMaxWidth().heightIn(min = 62.dp)
            .clickable { detail = c to closedAt }
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(40.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                .background(if (closedAt != null) offColor() else kindColor))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(host.ifEmpty { "未知主机" } +
                        (md?.s("destinationPort")?.let { ":$it" } ?: ""),
                        fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                        color = if (closedAt != null) text2Color()
                            else MiuixTheme.colorScheme.onBackground,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    Text((md?.s("network") ?: "tcp").uppercase(),
                        fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                        color = text2Color(), maxLines = 1)
                }
                Spacer(Modifier.height(2.dp))
                Text(listOf(kind, chains.ifEmpty { kind },
                    if (byProcess) "" else processOf(c),
                    if (closedAt != null) "已关闭 $closedAt" else "")
                    .filter { it.isNotEmpty() }.distinct().joinToString(" · "),
                    fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    color = text2Color(), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text("↑ ${Logic.humanBytes(c.d("upload", 0.0))}   ↓ ${Logic.humanBytes(c.d("download", 0.0))}" +
                    if (user.isNotEmpty()) "   ·   $user" else "",
                    fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            if (closedAt == null) {
                Box(Modifier.size(36.dp).clip(CircleShape)
                    .background(badColor().copy(alpha = 0.10f))
                    .clickable {
                        val id = c.s("id")
                        runAsync({
                            Root.api("DELETE", "/connections/" + Root.enc(id), null)
                            "已断开该连接"
                        }) { ok, err -> toast(ok ?: err ?: ""); reload() }
                    }, contentAlignment = Alignment.Center) {
                    Icon(MiuixIcons.Close, contentDescription = "断开此连接",
                        modifier = Modifier.size(17.dp), tint = badColor())
                }
            } else {
                Text("已关闭", fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                    color = text2Color(), maxLines = 1)
            }
        }
    }

    SecondaryPage("连接 · ${conns.size} 条" +
            if (showClosed && closedConns.isNotEmpty()) " · 已关闭 ${closedConns.size}" else "",
        onBack = onDismiss) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(bottom = 16.dp)) {
            // vc53 顶部摘要：活跃/代理/直连/拒绝一眼看清，与首页状态色统一
            Row(Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(groupCardColor())
                .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("活跃 ${conns.size} 条", fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("代理 ${connCounts["代理"] ?: 0} · 直连 ${connCounts["直连"] ?: 0} · 拒绝 ${connCounts["拒绝"] ?: 0}" +
                        " · " + if (sortByTraffic) "按流量排序" else "按时长排序",
                        fontSize = 12.sp, color = text2Color(), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(8.dp).clip(CircleShape)
                    .background(if (autoRefresh) okColor() else offColor()))
                Spacer(Modifier.width(6.dp))
                Text(if (autoRefresh) "实时" else "已暂停", fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, color = text2Color(), maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SheetHint("显示 ${shownConns.size} 条",
                    Modifier.weight(1f))
                CompactPill(if (loading) "刷新中…" else "刷新", enabled = !loading) { reload() }
                Spacer(Modifier.width(10.dp))
                CompactPill("全部断开", enabled = conns.isNotEmpty(), danger = true) {
                    confirmAll = true
                }
            }
            Spacer(Modifier.height(8.dp))
            SheetSearch(connQuery, { connQuery = it }, "搜索主机 / 进程 / 链路",
                Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("全部", "代理", "直连", "拒绝").forEach { f ->
                    CompactPill(f, selected = connFilter == f, dense = true,
                        modifier = Modifier.weight(1f)) { connFilter = f }
                }
                IconPill(MiuixIcons.Sort,
                    desc = if (sortByTraffic) "当前按流量排序，点按切换按时长"
                           else "当前按时长排序，点按切换按流量",
                    label = if (sortByTraffic) "流量" else "时长",
                    selected = true) {
                    sortByTraffic = !sortByTraffic
                    val msg = if (sortByTraffic) "已按流量排序（大到小）"
                              else "已按时长排序（最早在前）"
                    toast(if (!sortTouched) "排序：$msg" else msg)
                    sortTouched = true
                }
                IconPill(if (autoRefresh) MiuixIcons.Pause else MiuixIcons.Play,
                    desc = if (autoRefresh) "暂停自动刷新" else "恢复自动刷新",
                    selected = !autoRefresh) {
                    autoRefresh = !autoRefresh
                    toast(if (autoRefresh) "已恢复自动刷新" else "已暂停自动刷新")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactPill(if (byProcess) "按进程显示中" else "按进程显示",
                    selected = byProcess, dense = true) {
                    byProcess = !byProcess
                    toast(if (byProcess) "已按进程分组显示" else "已恢复平铺列表")
                }
                CompactPill("显示已关闭" +
                    if (closedConns.isNotEmpty()) " ${closedConns.size}" else "",
                    selected = showClosed, dense = true) {
                    showClosed = !showClosed
                    toast(if (showClosed) "已显示已关闭连接（本地留存）"
                          else "已隐藏已关闭连接")
                }
                Spacer(Modifier.weight(1f))
                Text("显示 ${shownConns.size} / 活跃 ${conns.size}",
                    fontSize = 12.sp, color = text2Color(), maxLines = 1)
            }
            Spacer(Modifier.height(9.dp))
            if (shownConns.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { UnifiedRow(MiuixIcons.Community,
                    if (conns.isEmpty()) "当前没有连接" else "没有匹配的连接",
                    if (conns.isEmpty()) "后端 /connections 返回为空" else "换个筛选试试") }
            } else {
                GroupCard(Modifier.fillMaxWidth()) {
                    LazyColumn(Modifier.fillMaxWidth().weight(1f),
                        state = rememberLazyListState()) {
                        grouped.forEach { (proc, items) ->
                            if (byProcess) {
                                item(key = "proc-$proc") {
                                    Row(Modifier.fillMaxWidth()
                                        .background(surface2Color().copy(alpha = 0.65f))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Icon(MiuixIcons.GridView, null,
                                            modifier = Modifier.size(16.dp),
                                            tint = accentColor())
                                        Spacer(Modifier.width(8.dp))
                                        Text(proc, fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                        Text("${items.size} 条 · " +
                                            Logic.humanBytes(items.sumOf {
                                                it.first.d("upload", 0.0) +
                                                    it.first.d("download", 0.0) }),
                                            fontSize = 12.sp, color = text2Color(),
                                            maxLines = 1)
                                    }
                                }
                            }
                            itemsIndexed(items,
                                key = { _, it -> it.first.s("id") +
                                    (it.second ?: "") }) { pos, (c, closedAt) ->
                                if (pos > 0) RowDivider()
                                ConnRow(c, closedAt)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmAll) {
        ConfirmSheet("全部断开", "断开全部 ${conns.size} 条连接，正在用的软件会重连。", "全部断开",
            onDismiss = { confirmAll = false }) {
            runAsync({ Root.api("DELETE", "/connections", null); "已断开全部连接" }) { ok, err ->
                toast(ok ?: err ?: ""); reload(); refreshAll(data)
            }
        }
    }
    val dPair = detail
    if (dPair != null) {
        val d = dPair.first
        val closedAt = dPair.second
        val md = d.o("metadata")
        AppSheet(show = true, title = if (closedAt != null) "连接详情 · 已关闭" else "连接详情",
            onDismissRequest = { detail = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 24.dp)
                .heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                Card(Modifier.fillMaxWidth()) {
                    @Composable fun row(
                        icon: androidx.compose.ui.graphics.vector.ImageVector,
                        k: String, v: String) {
                        if (v.isNotEmpty()) UnifiedRow(icon, k, v, summaryMaxLines = 2)
                    }
                    row(MiuixIcons.Location, "主机",
                        (md?.s("host")?.ifEmpty { md.s("destinationIP") } ?: "") +
                        (md?.s("destinationPort")?.let { ":$it" } ?: ""))
                    row(MiuixIcons.Link, "链路",
                        d.a("chains")?.strs()?.joinToString(" → ") ?: "")
                    row(MiuixIcons.UploadCloud, "上行 / 下行",
                        Logic.humanBytes(d.d("upload", 0.0)) + " / " +
                        Logic.humanBytes(d.d("download", 0.0)))
                    row(MiuixIcons.Community, "来源",
                        listOf(md?.s("sourceIP") ?: "", md?.s("sourcePort") ?: "")
                            .filter { it.isNotEmpty() }.joinToString(":"))
                    row(MiuixIcons.Contacts, "用户", md?.s("inboundUser") ?: "")
                    row(MiuixIcons.GridView, "进程", processOf(d))
                    row(MiuixIcons.Layers, "入站",
                        listOf(md?.s("type") ?: "", md?.s("network") ?: "",
                            md?.s("inboundName") ?: "")
                            .filter { it.isNotEmpty() }.joinToString(" · "))
                    row(MiuixIcons.ListView, "命中规则", d.s("rule") +
                        if (d.s("rulePayload").isNotEmpty())
                            " · " + d.s("rulePayload") else "")
                    row(MiuixIcons.Timer, "开始时间",
                        d.s("start").replace("T", " ").take(19))
                    if (closedAt != null) row(MiuixIcons.Close, "关闭时间", closedAt)
                    row(MiuixIcons.Info, "连接 ID", d.s("id"))
                }
                Spacer(Modifier.height(16.dp))
                val ruleHost = (md?.s("host") ?: "").ifEmpty { md?.s("destinationIP") ?: "" }
                Box(Modifier.fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    .background(accentColor())
                    .clickable {
                        if (ruleHost.isEmpty()) toast("这条连接没有主机域名，无法添加规则")
                        else { addRuleHost = ruleHost; detail = null }
                    }
                    .padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text("添加为自定义规则", fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    TextButton(text = "关闭", modifier = Modifier.weight(1f),
                        onClick = { detail = null })
                    if (closedAt == null) {
                        Spacer(Modifier.width(12.dp))
                        TextButton(text = "断开此连接", modifier = Modifier.weight(1f),
                            onClick = {
                                val id = d.s("id"); detail = null
                                runAsync({
                                    Root.api("DELETE",
                                        "/connections/" + Root.enc(id), null)
                                    "已断开该连接"
                                }) { ok, err -> toast(ok ?: err ?: ""); reload() }
                            })
                    }
                }
            }
        }
    }
    val arh = addRuleHost
    if (arh != null) {
        RuleSheet(data, -1, arh, toast, onDismiss = { addRuleHost = null }) { success, mutate ->
            applyChange(data, success, mutate) { ok, err ->
                toast(ok ?: err ?: "")
                if (ok != null) { addRuleHost = null; onDismiss() }
            }
        }
    }
}
