package one.wabbit.lang.xml

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class XmlEntitiesAndNamespacesSpec {
    @Test
    fun `decodeXmlText performs single-pass XML 1_0 decoding and reports unresolved refs`() {
        val result =
            decodeXmlText(
                "&amp;lt; &lt;&gt;&quot;&apos; &#49; &#x1F600; &#000065; &foo; &#xD800; &#0; a & b ?x=1&y=2",
            )

        assertEquals(
            "&lt; <>\"' 1 \uD83D\uDE00 A &foo; &#xD800; &#0; a & b ?x=1&y=2",
            result.text,
        )
        assertEquals(listOf("&foo;", "&#xD800;", "&#0;"), result.unresolvedReferences)
    }

    @Test
    fun `decodeXmlText normalizes literal attribute whitespace without altering numeric whitespace refs`() {
        val raw = "a\r\nb\rc\nd\te&#10;&#13;&#9;f"
        val normalized = decodeXmlText(raw, normalizeAttributeWhitespace = true)
        assertEquals("a b c d e\n\r\tf", normalized.text)
        assertEquals(emptyList(), normalized.unresolvedReferences)

        val unnormalized = decodeXmlText(raw, normalizeAttributeWhitespace = false)
        assertEquals("a\r\nb\rc\nd\te\n\r\tf", unnormalized.text)
    }

    @Test
    fun `XmlAttrValue decodeString decodes predefined and numeric XML 1_0 references`() {
        val doc =
            XmlDocument.parseWithTextOnlySpans(
                """<sheet name="Q1 &amp;lt; &quot;Ops&quot; &apos;26&apos;" r:id="rId&#49;" icon="&#x1F600;" multi="a&#10;b"/>""",
            )
        val root = doc.root
        assertEquals("""Q1 &lt; "Ops" '26'""", root.attr("name")?.decodeString())
        assertEquals("rId1", root.attr("r:id")?.decodeString())
        assertEquals("\uD83D\uDE00", root.attr("icon")?.decodeString())
        assertEquals("a\nb", root.attr("multi")?.decodeString())
    }

    @Test
    fun `XmlNamespaceScope resolves default namespaces, prefixed attrs, rebinding, and unbinding`() {
        val xml =
            """
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                      xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                      xmlns:xml="http://example.invalid/ignored">
              <sheets>
                <sheet name="Summary" r:id="rId&#49;" xml:space="preserve"/>
                <other xmlns="" local="yes"/>
                <x:custom xmlns:x="urn:a&amp;b" x:k="v"/>
              </sheets>
            </workbook>
            """.trimIndent()

        val doc = XmlDocument.parseWithTextOnlySpans(xml)
        val root = doc.root
        val rootScope = XmlNamespaceScope.Root.enter(root)

        val mainNs = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        val relNs = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

        assertEquals(XmlExpandedName(mainNs, "workbook"), rootScope.resolveElementName(root))
        assertEquals(XmlNamespaceScope.XML_NAMESPACE_URI, rootScope.prefixes["xml"])

        val sheetsList = root.childTags(rootScope, mainNs, "sheets")
        assertEquals(1, sheetsList.size)
        val sheets = sheetsList.single()
        val sheetsScope = rootScope.enter(sheets)

        val sheet = sheets.childTags(sheetsScope, mainNs, "sheet").single()
        val sheetScope = sheetsScope.enter(sheet)

        // Unprefixed attributes do not inherit default namespace.
        assertNull(sheet.attr(sheetScope, mainNs, "name"))
        assertEquals("Summary", sheet.attr(sheetScope, null, "name")?.value?.value?.decodeString())

        // Prefixed attributes resolve via prefix binding.
        val relAttr = assertNotNull(sheet.attr(sheetScope, relNs, "id"))
        assertEquals("rId1", relAttr.value.value.decodeString())

        // Reserved xml: prefix resolves to XML namespace even if document tried to rebind it.
        val spaceAttr = assertNotNull(sheet.attr(sheetScope, XmlNamespaceScope.XML_NAMESPACE_URI, "space"))
        assertEquals("preserve", spaceAttr.value.value.decodeString())

        // Child unbinding default namespace via xmlns="".
        val other = sheets.childTags(sheetsScope, null, "other").single()
        assertEquals("yes", other.attr(sheetsScope, null, "local")?.value?.value?.decodeString())

        // Child self-declaring prefix with entity-encoded URI.
        val custom = sheets.childTags(sheetsScope, "urn:a&b", "custom").single()
        assertEquals("v", custom.attr(sheetsScope, "urn:a&b", "k")?.value?.value?.decodeString())
    }
}
