package com.yiqiu.shirohaquiz.importer.assets

/** Resolves workbook relationships only. No formula evaluation or remote reads. */
internal class CellPictures(
    xml: (String) -> String,
    picture: (String, String) -> String?
) {
    private fun String.blocks(tag: String) =
        Regex("""<(?:\w+:)?$tag\b[^>]*>[\s\S]*?</(?:\w+:)?$tag>""").findAll(this).map { it.value }.toList()
    private fun String.attr(name: String) = Regex("""\s$name="([^"]*)"""").find(this)?.groupValues?.get(1)
    private fun String.tags(tag: String) = Regex("""<(?:\w+:)?$tag\b[^>]*>""").findAll(this).map { it.value }.toList()
    private val wps = xml("xl/cellimages.xml").blocks("cellImage").associate {
        val id = it.tags("cNvPr").firstOrNull()?.attr("name")
        val rel = it.tags("blip").firstOrNull()?.attr("r:embed")
        id to rel?.let { rid -> picture("xl/cellimages.xml", rid) }
    }
    private val metadata = xml("xl/metadata.xml")
    private val types = metadata.tags("metadataType").map { it.attr("name") }
    private val records = metadata.blocks("valueMetadata").firstOrNull()?.blocks("bk").orEmpty()
    private val indexes = metadata.blocks("futureMetadata").firstOrNull { it.attr("name") == "XLRICHVALUE" }
        ?.blocks("bk")?.map { it.tags("rvb").firstOrNull()?.attr("i")?.toIntOrNull() }.orEmpty()
    private val structures = xml("xl/richData/rdrichvaluestructure.xml").blocks("s").map { s ->
        s.tags("k").indexOfFirst { it.attr("n") == "_rvRel:LocalImageIdentifier" }
    }
    private val values = xml("xl/richData/rdrichvalue.xml").blocks("rv").map { rv ->
        val slot = structures.getOrNull(rv.attr("s")?.toIntOrNull() ?: 0) ?: -1
        rv.blocks("v").getOrNull(slot)?.substringAfter('>')?.substringBefore('<')?.trim()?.toIntOrNull()
    }
    private val rels = xml("xl/richData/richValueRel.xml").tags("rel").map { tag ->
        tag.attr("r:id")?.let { picture("xl/richData/richValueRel.xml", it) }
    }
    fun resolve(cell: String): String? {
        val id = Regex("""DISPIMG\s*\(\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(cell.replace("&quot;", "\""))?.groupValues?.get(1)
        if (id != null) return wps[id]
        val record = records.getOrNull((cell.attr("vm")?.toIntOrNull() ?: 0) - 1) ?: return null
        val value = record.tags("rc").firstOrNull {
            types.getOrNull((it.attr("t")?.toIntOrNull() ?: 0) - 1) == "XLRICHVALUE"
        }?.attr("v")?.toIntOrNull() ?: return null
        val index = indexes.getOrNull(value) ?: return null
        return rels.getOrNull(values.getOrNull(index) ?: return null)
    }
}

internal fun spreadsheetColumn(index: Int): String {
    var i = index + 1
    var name = ""
    while (i > 0) {
        name = ('A' + (i - 1) % 26) + name
        i = (i - 1) / 26
    }
    return name
}
