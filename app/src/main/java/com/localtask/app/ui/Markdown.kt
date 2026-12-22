package com.localtask.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

private val inline = Regex("""\*\*(.+?)\*\*|\*(.+?)\*|`(.+?)`|~~(.+?)~~""")

/** Small Markdown subset: headings, bullets, **bold**, *italic*, `code`, ~~strike~~. */
fun markdown(source: String): AnnotatedString = buildAnnotatedString {
    source.lines().forEachIndexed { index, raw ->
        if (index > 0) append('\n')
        val heading = raw.startsWith("#")
        val line = when {
            heading -> raw.trimStart('#').trim()
            raw.startsWith("- ") || raw.startsWith("* ") -> "•  " + raw.drop(2)
            else -> raw
        }
        val base = if (heading) SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp) else SpanStyle()
        withStyle(base) {
            var last = 0
            for (match in inline.findAll(line)) {
                append(line.substring(last, match.range.first))
                val (bold, italic, code, strike) = match.destructured
                when {
                    bold.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
                    italic.isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
                    code.isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(code) }
                    else -> withStyle(SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)) { append(strike) }
                }
                last = match.range.last + 1
            }
            append(line.substring(last))
        }
    }
}

@Composable
fun MarkdownText(source: String) {
    Text(markdown(source), style = MaterialTheme.typography.bodySmall)
}
