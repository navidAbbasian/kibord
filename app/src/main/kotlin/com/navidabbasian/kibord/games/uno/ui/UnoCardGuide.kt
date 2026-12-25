package com.navidabbasian.kibord.games.uno.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.cards.DeskCard
import com.navidabbasian.kibord.core.cards.DeskFace
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.games.uno.engine.UnoCard
import com.navidabbasian.kibord.games.uno.engine.UnoColor
import com.navidabbasian.kibord.games.uno.engine.UnoKind

private data class Example(val card: UnoCard, val name: String, val effect: String)

private val examples = listOf(
    Example(UnoCard(1, UnoKind.DRAW_TWO, UnoColor.RED), "مثبت دو",
        "نفر بعد خودکار ۲ کارت می‌گیره و نوبتش رد می‌شه."),
    Example(UnoCard(2, UnoKind.WILD_DRAW_FOUR, null), "مثبت چهار و تغییر رنگ",
        "فقط وقتی رنگ فعال رو نداری می‌تونی بازیش کنی. رنگ بعدی رو انتخاب کن. نفر بعد ۴ کارت می‌گیره و نوبتش رد می‌شه."),
    Example(UnoCard(3, UnoKind.SKIP, UnoColor.BLUE), "رد نوبت",
        "نفر بعد یک نوبت بازی نمی‌کنه. توی بازی دونفره دوباره نوبت خودته."),
    Example(UnoCard(4, UnoKind.REVERSE, UnoColor.GREEN), "برعکس",
        "جهت گردش میز عوض می‌شه. اگه دو نفر باشید، دوباره خودت بازی می‌کنی."),
    Example(UnoCard(5, UnoKind.WILD, null), "تغییر رنگ",
        "روی هر رنگی می‌تونی بندازیش و رنگی رو که نفر بعد باید باهاش بازی کنه انتخاب کنی."),
    Example(UnoCard(6, UnoKind.NUMBER, UnoColor.YELLOW, 7), "هفت · تعویض دست",
        "فقط در حالت هفت‌صفر، یک نفر رو انتخاب کن تا همهٔ کارت‌های دستتون با هم عوض بشن."),
    Example(UnoCard(8, UnoKind.SHIFT, UnoColor.BLUE), "ماه • دو رو", "رو و پشت همه عوض می‌شن. قرمز و سبز، زرد و آبی جابه‌جا می‌شن. شب مثبت دو سه کارت جریمه داره."),
    Example(UnoCard(9, UnoKind.BATTERY, UnoColor.YELLOW), "صاعقه • جرقه", "عددها شارژ می‌دن. صاعقه شارژت رو مصرف می‌کنه و با شارژ کامل روی هر رنگی سه کارت جریمه داره."),
    Example(UnoCard(10, UnoKind.ASSIST, UnoColor.GREEN), "پل • هم‌یار", "نوبت مستقیم به هم‌تیمی روبه‌رو می‌رسه."),
    Example(UnoCard(7, UnoKind.NUMBER, UnoColor.RED, 0), "صفر · گردش دست‌ها",
        "فقط در حالت هفت‌صفر، دست هر نفر در جهت فلش میز به نفر بعد می‌رسه."),
)

@Composable
internal fun UnoCardGuide() {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("کارت‌های ویژهٔ اونو", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        examples.forEachIndexed { index, example ->
            if (index == 2) {
                Text("در حالت «بی‌رحم» می‌تونی با کارت جریمهٔ هم‌نوع جواب بدی. مثلاً دو تا مثبت دو پشت سر هم، جریمه رو به ۴ کارت می‌رسونن. اولین نفری که جواب مجاز نداره، همه رو خودکار می‌گیره.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, lineHeight = 22.sp)
            }
            Row(
                Modifier.fillMaxWidth().background(colors.surfaceVariant.copy(alpha = .55f), kiShape(16.dp))
                    .padding(12.dp).testTag("uno-guide-${example.card.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                DeskFace(DeskCard(example.card), 54.dp, Modifier.clearAndSetSemantics {
                    contentDescription = "کارت " + example.name
                })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(example.name, style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                    Text(example.effect, style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant, lineHeight = 21.sp)
                }
            }
        }
    }
}
