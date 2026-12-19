package com.zirakusa.nivel.data

/**
 * Where everything of a form's PDF report goes: A4 landscape pages (842 × 595 points) with the form's name on top, the
 * cover and the conclusion as wrapped paragraphs, the table with its header on each page and a footer. Texts too wide
 * for their column are cut. [measure] gives a text's width for a style (the PDF uses Android's Paint; tests a stand-in),
 * so this is pure and tested; the page only draws the items.
 */
object FormReport {
    enum class Style { TITLE, BODY, HEADER, CELL, WARN, FOOTER }
    data class Item(val text: String, val x: Float, val y: Float, val style: Style)
    data class Page(val items: List<Item>)

    const val WIDTH = 842
    const val HEIGHT = 595
    const val MARGIN = 36f
    const val ROWS_PER_PAGE = 28
    private const val LINE = 16f

    /** [text] cut until it fits [max] wide. */
    fun clip(text: String, max: Float, style: Style, measure: (String, Style) -> Float): String {
        var t = text
        while (t.isNotEmpty() && measure(t, style) > max) t = t.dropLast(1)
        return t
    }

    /** A paragraph broken into lines that fit [max] (words longer than a line are cut). */
    fun wrap(text: String, max: Float, measure: (String, Style) -> Float): List<String> = text.split('\n').flatMap { para ->
        val lines = mutableListOf<String>(); var line = ""
        para.split(' ').forEach { word ->
            val next = if (line.isEmpty()) word else "$line $word"
            if (measure(next, Style.BODY) > max && line.isNotEmpty()) { lines.add(line); line = word } else line = next
        }
        lines.add(line)
        lines.map { clip(it, max, Style.BODY, measure) }
    }

    fun pages(form: Forms.Form, unit: LengthUnit, measure: (String, Style) -> Float): List<Page> {
        val inner = WIDTH - 2 * MARGIN
        val colW = inner / form.fields.size.coerceAtLeast(1)
        val pages = Forms.reportPages(form, ROWS_PER_PAGE)
        return pages.mapIndexed { n, p ->
            val items = mutableListOf(Item(clip(form.name, inner, Style.TITLE, measure), MARGIN, MARGIN + 16, Style.TITLE))
            fun paragraph(body: String) {
                var y = MARGIN + 56
                wrap(body, inner, measure).forEach { if (y < HEIGHT - MARGIN - 20) { items.add(Item(it, MARGIN, y, Style.BODY)); y += 18f } }
            }
            when (p) {
                Forms.Page.Cover -> paragraph(form.cover)
                Forms.Page.Conclusion -> paragraph(form.conclusion)
                is Forms.Page.Table -> {
                    var y = MARGIN + 46
                    form.fields.forEachIndexed { i, f -> items.add(Item(clip(f.label, colW - 4, Style.HEADER, measure), MARGIN + i * colW, y, Style.HEADER)) }
                    y += LINE
                    (p.from until p.to).forEach { r ->
                        form.fields.forEachIndexed { i, f ->
                            val c = Forms.cell(form, form.rows[r], f, unit)
                            val style = if (c.outOfTolerance || c.problem != null) Style.WARN else Style.CELL
                            items.add(Item(clip(c.text, colW - 4, style, measure), MARGIN + i * colW, y, style))
                        }
                        y += LINE
                    }
                }
            }
            items.add(Item("Herramientas · ${n + 1}/${pages.size}", MARGIN, HEIGHT - 18f, Style.FOOTER))
            Page(items)
        }
    }
}
