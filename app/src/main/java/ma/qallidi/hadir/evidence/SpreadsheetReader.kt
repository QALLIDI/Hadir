package ma.qallidi.hadir.evidence

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import ma.qallidi.hadir.domain.engine.Csv
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/** Reads an HR report picked by the user into rows of text. CSV and XLSX (first sheet); PDF comes later. */
object SpreadsheetReader {

    class UnsupportedFormat(message: String) : Exception(message)

    fun fileName(context: Context, uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment ?: "report"

    fun read(context: Context, uri: Uri): List<List<String>> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw UnsupportedFormat("Couldn't open the file.")
        val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        return when {
            isZip -> readXlsx(bytes)
            bytes.size > 4 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "%PDF" ->
                throw UnsupportedFormat("PDF reports aren't supported yet. Export the report as Excel or CSV.")
            else -> Csv.parse(decode(bytes))
        }
    }

    /** UTF-8 when valid, otherwise Windows-1252 (common for French Excel CSV exports). */
    private fun decode(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        return if ('�' in utf8) String(bytes, charset("windows-1252")) else utf8
    }

    private fun readXlsx(bytes: ByteArray): List<List<String>> {
        val entries = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == "xl/sharedStrings.xml" || e.name.startsWith("xl/worksheets/sheet")) entries[e.name] = zip.readBytes()
            }
        }
        val sheetName = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }
            .minByOrNull { it.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }
            ?: throw UnsupportedFormat("This Excel file has no sheet.")
        val shared = entries["xl/sharedStrings.xml"]?.let(::sharedStrings).orEmpty()
        return sheet(requireNotNull(entries[sheetName]) { "sheet missing" }, shared)
    }

    private fun parser(bytes: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setInput(ByteArrayInputStream(bytes), "UTF-8")
    }

    private fun sharedStrings(bytes: ByteArray): List<String> {
        val out = mutableListOf<String>()
        val p = parser(bytes)
        val sb = StringBuilder()
        var inT = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "si" -> sb.clear()
                    "t" -> inT = true
                }
                XmlPullParser.TEXT -> if (inT) sb.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "t" -> inT = false
                    "si" -> out += sb.toString()
                }
            }
        }
        return out
    }

    private fun sheet(bytes: ByteArray, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val p = parser(bytes)
        var row = sortedMapOf<Int, String>()
        var col = 0
        var type: String? = null
        val value = StringBuilder()
        var inValue = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> row = sortedMapOf()
                    "c" -> {
                        col = columnIndex(p.getAttributeValue(null, "r")) ?: (row.lastKey0() + 1)
                        type = p.getAttributeValue(null, "t")
                        value.clear()
                    }
                    "v", "t" -> inValue = true
                }
                XmlPullParser.TEXT -> if (inValue) value.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        val raw = value.toString()
                        row[col] = if (type == "s") raw.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty() else raw
                    }
                    "row" -> if (row.isNotEmpty()) {
                        val width = row.lastKey() + 1
                        rows += List(width) { row[it].orEmpty() }
                    }
                }
            }
        }
        return rows
    }

    private fun java.util.SortedMap<Int, String>.lastKey0(): Int = if (isEmpty()) -1 else lastKey()

    /** "C12" → 2. */
    private fun columnIndex(ref: String?): Int? {
        val letters = ref?.takeWhile { it.isLetter() }?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
        return letters.fold(0) { acc, ch -> acc * 26 + (ch - 'A' + 1) } - 1
    }
}
