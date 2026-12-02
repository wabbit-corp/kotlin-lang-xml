package one.wabbit.lang.xml.parsing

import kotlin.test.Test
import kotlin.test.Ignore
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import one.wabbit.lang.xml.XmlAttrValue
import one.wabbit.lang.xml.XmlElement
import one.wabbit.lang.xml.XmlToken
import one.wabbit.parsing.CharInput
import one.wabbit.parsing.TextAndPosSpan

class XmlScannerSpec {
    fun scanAll(s: String): List<XmlToken<TextAndPosSpan>> {
        val input = CharInput.withTextAndPosSpans(s)
        val scanner = XmlScanner(input)
        val tokens = mutableListOf<XmlToken<TextAndPosSpan>>()
        while (scanner.current !is XmlToken.EOF) {
            tokens.add(scanner.current)
            scanner.advance()
        }
        return tokens
    }

    private val String.escaped
        get(): String {
            val sb = StringBuilder()
            for (c in this) {
                when (c) {
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    '\\' -> sb.append("\\\\")
                    '\"' -> sb.append("\\\"")
                    '\'' -> sb.append("\\'")
                    else -> sb.append(c)
                }
            }

            return "\"" + sb.toString() + "\""
        }

    fun print(element: XmlElement<TextAndPosSpan>, indent: Int = 0) {
        val indentString = " ".repeat(indent)
        when (element) {
            is XmlElement.Tag -> {
                println(
                    "${indentString}OPEN    : ${element.openTag.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
                element.children.forEach { print(it, indent + 3) }
                val closeTag = element.closeTag
                if (closeTag != null) {
                    println(
                        "${indentString}CLOSE   : ${closeTag.rawXML(TextAndPosSpan.spanLike).escaped}"
                    )
                }
            }
            is XmlElement.PI ->
                println(
                    "${indentString}PI      : ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
            is XmlElement.Text ->
                println(
                    "${indentString}TEXT    : ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
            is XmlElement.CDATA ->
                println(
                    "${indentString}CDATA   : ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
            is XmlElement.EntityRef ->
                println(
                    "${indentString}ENTITY  : ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
            is XmlElement.Comment ->
                println(
                    "${indentString}COMMENT : ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
            is XmlElement.UnopenedTag ->
                println(
                    "${indentString}UNOPENED: ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
            is XmlElement.UnclosedTag ->
                println(
                    "${indentString}UNCLOSED: ${element.rawXML(TextAndPosSpan.spanLike).escaped}"
                )
        }
    }

    private fun <A> A.shouldEqual(that: A) {
        assertEquals(that, this)
    }

    @Test
    fun `test scanner`() {
        // FIXME
        //        run {
        //            val r = scanAll("<!----->")
        //            r[0].let { it as XmlToken.Comment; it.span.raw.shouldEqual("<!----->") }
        //        }

        run {
            val r = scanAll("<b attr2=\"value2\"/>")
            r[0].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.closing.shouldEqual(true)
                it.attrs.size.shouldEqual(1)
                it.attrs[0].name.value.shouldEqual("attr2")
                it.attrs[0].value.value.shouldEqual(XmlAttrValue.String("value2"))
            }
        }

        run {
            val r = scanAll("a <b>")
            r[0].let {
                it as XmlToken.Text
                it.text.span.raw.shouldEqual("a ")
            }
            r[1].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.attrs.shouldEqual(emptyList())
            }
        }

        run {
            val r = scanAll("a <b/>")
            r[0].let {
                it as XmlToken.Text
                it.text.span.raw.shouldEqual("a ")
            }
            r[1].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.closing.shouldEqual(true)
                it.attrs.shouldEqual(emptyList())
            }
        }

        run {
            val r = scanAll("a <b attr='value'/>")
            r[0].let {
                it as XmlToken.Text
                it.text.span.raw.shouldEqual("a ")
            }
            r[1].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.closing.shouldEqual(true)
                it.attrs.size.shouldEqual(1)
                it.attrs[0].name.value.shouldEqual("attr")
                it.attrs[0].value.value.shouldEqual(XmlAttrValue.String("value"))
            }
        }

        run {
            val r = scanAll("a <b attr='value' attr2=\"value2\"/>")
            r[0].let {
                it as XmlToken.Text
                it.text.span.raw.shouldEqual("a ")
            }
            r[1].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.closing.shouldEqual(true)
                it.attrs.size.shouldEqual(2)
                it.attrs[0].name.value.shouldEqual("attr")
                it.attrs[0].value.value.shouldEqual(XmlAttrValue.String("value"))
                it.attrs[1].name.value.shouldEqual("attr2")
                it.attrs[1].value.value.shouldEqual(XmlAttrValue.String("value2"))
            }
        }

        run {
            val r = scanAll("a <b attr='value' attr2=\"value2\" attr3=9.4/>")
            r.size.shouldEqual(2)
            r[0].let {
                it as XmlToken.Text
                it.text.span.raw.shouldEqual("a ")
            }
            r[1].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.closing.shouldEqual(true)
                it.attrs.size.shouldEqual(3)
                it.attrs[0].name.value.shouldEqual("attr")
                it.attrs[0].value.value.shouldEqual(XmlAttrValue.String("value"))
                it.attrs[1].name.value.shouldEqual("attr2")
                it.attrs[1].value.value.shouldEqual(XmlAttrValue.String("value2"))
                it.attrs[2].name.value.shouldEqual("attr3")
                it.attrs[2].value.value.shouldEqual(XmlAttrValue.Real("9.4"))
            }
        }

        run {
            val r = scanAll("a <b attr='value' attr2=\"value2\" attr3=9.4 attr4=true/>")
            r.size.shouldEqual(2)
            r[0].let {
                it as XmlToken.Text
                it.text.span.raw.shouldEqual("a ")
            }
            r[1].let {
                it as XmlToken.OpeningTag
                it.name.value.shouldEqual("b")
                it.closing.shouldEqual(true)
                it.attrs.size.shouldEqual(4)
                it.attrs[0].name.value.shouldEqual("attr")
                it.attrs[0].value.value.shouldEqual(XmlAttrValue.String("value"))
                it.attrs[1].name.value.shouldEqual("attr2")
                it.attrs[1].value.value.shouldEqual(XmlAttrValue.String("value2"))
                it.attrs[2].name.value.shouldEqual("attr3")
                it.attrs[2].value.value.shouldEqual(XmlAttrValue.Real("9.4"))
                it.attrs[3].name.value.shouldEqual("attr4")
                it.attrs[3].value.value.shouldEqual(XmlAttrValue.Boolean(true))
            }
        }
    }

    @Test
    fun `comments`() {
        run {
            val r = scanAll("<!-- -->")
            r.size.shouldEqual(1)
            r[0].let {
                it as XmlToken.Comment
                it.span.span.raw.shouldEqual("<!-- -->")
            }
        }

        run {
            val r = scanAll("<!---->")
            r.size.shouldEqual(1)
            r[0].let {
                it as XmlToken.Comment
                it.span.span.raw.shouldEqual("<!---->")
            }
        }
    }

    @Test
    fun `simple boolean attributes`() {
        val r = scanAll("<b a=0 y=true/>")
        r[0].let {
            it as XmlToken.OpeningTag
            it.name.value.shouldEqual("b")
            it.closing.shouldEqual(true)
            it.attrs.size.shouldEqual(2)
            it.attrs[0].name.value.shouldEqual("a")
            it.attrs[0].value.value.shouldEqual(XmlAttrValue.Integer("0"))
            it.attrs[1].name.value.shouldEqual("y")
            it.attrs[1].value.value.shouldEqual(XmlAttrValue.Boolean(true))
        }
    }

    @Test
    fun `simple real attributes`() {
        val r = scanAll("<b a=0 y=1.0/>")
        r[0].let {
            it as XmlToken.OpeningTag
            it.name.value.shouldEqual("b")
            it.closing.shouldEqual(true)
            it.attrs.size.shouldEqual(2)
            it.attrs[0].name.value.shouldEqual("a")
            it.attrs[0].value.value.shouldEqual(XmlAttrValue.Integer("0"))
            it.attrs[1].name.value.shouldEqual("y")
            it.attrs[1].value.value.shouldEqual(XmlAttrValue.Real("1.0"))
        }
    }

    @Test
    fun `simple integer attributes`() {
        val r = scanAll("<b a=0 y=1/>")
        r[0].let {
            it as XmlToken.OpeningTag
            it.name.value.shouldEqual("b")
            it.closing.shouldEqual(true)
            it.attrs.size.shouldEqual(2)
            it.attrs[0].name.value.shouldEqual("a")
            it.attrs[0].value.value.shouldEqual(XmlAttrValue.Integer("0"))
            it.attrs[1].name.value.shouldEqual("y")
            it.attrs[1].value.value.shouldEqual(XmlAttrValue.Integer("1"))
        }
    }

    //    @Test fun `simpler boolean attribute`() {
    //        val r = scanAll("<c dark_green>")
    //        r[0].let {
    //            it as XmlToken.StartTag
    //            it.name.value.shouldEqual("c")
    //            it.closing.shouldEqual(false)
    //            it.attrs.size.shouldEqual(1)
    //            it.attrs[0].name.value.shouldEqual("dark_green")
    //            it.attrs[0].value.value.shouldEqual(XmlAttrValue.Boolean(true))
    //        }
    //    }

    @Test
    fun `newline between attributes`() {
        val text =
            """
            <ref id="opportunity-cost-not-simple-or-fundamental"
                url="https://citeseerx.ist.psu.edu/viewdoc/download?doi=10.1.1.876.4712&rep=rep1&type=pdf">
            """
                .trimIndent()

        val r = scanAll(text.trim())
        r[0].let {
            it as XmlToken.OpeningTag
            it.name.value.shouldEqual("ref")
            it.closing.shouldEqual(false)
            it.attrs.size.shouldEqual(2)
            it.attrs[0].name.value.shouldEqual("id")
            it.attrs[0]
                .value
                .value
                .shouldEqual(XmlAttrValue.String("opportunity-cost-not-simple-or-fundamental"))
            it.attrs[1].name.value.shouldEqual("url")
            it.attrs[1]
                .value
                .value
                .shouldEqual(
                    XmlAttrValue.String(
                        "https://citeseerx.ist.psu.edu/viewdoc/download?doi=10.1.1.876.4712&rep=rep1&type=pdf"
                    )
                )
        }
    }

    //    @Test fun `two simpler boolean attributes`() {
    //        val r = scanAll("<c test test2>")
    //        r[0].let {
    //            it as XmlToken.StartTag
    //            it.name.value.shouldEqual("c")
    //            it.closing.shouldEqual(false)
    //            it.attrs.size.shouldEqual(2)
    //            it.attrs[0].name.value.shouldEqual("test")
    //            it.attrs[0].value.value.shouldEqual(XmlAttrValue.Boolean(true))
    //            it.attrs[1].name.value.shouldEqual("test2")
    //            it.attrs[1].value.value.shouldEqual(XmlAttrValue.Boolean(true))
    //        }
    //    }

    @Test
    fun `unclosed tag`() {
        val text = "<name>Sets and non-regular types <cite id=\"yt-sets\"></name>"
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        println(document.findAllInvalidTags())
        assertTrue(document.findAllInvalidTags().size == 1)
    }

    @Test
    fun `newlines between attributes`() {
        val text =
            """
            <wozzle
                       foo="a"
                       bar="b"
                       baz="2"
                       beh="L"/>
        """
                .trim()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        assertTrue(document.children[0] is XmlElement.Tag)
    }

    @Test
    fun `whitespaces around =`() {
        val text =
            """
            <foo
               id = "4124125-1"
               title="AAAAA"
               score="24124.124"
               subtitle="abc"/>
        """
                .trim()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        assertTrue(document.children[0] is XmlElement.Tag)
    }

    @Test
    fun `CDATA tag`() {
        val text =
            """
										<![CDATA[(OKAY if <120 mL/min/1.73m2
Otherwise, multiply by 1.21)]]>
        """
                .trim()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        val element = document.children[0]
        assertTrue(element is XmlElement.CDATA)
    }

    @Test
    fun `XML start tag`() {
        val text =
            """
            <?xml version='1.0' encoding='UTF-8'?>
        """
                .trim()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        assertTrue(document.children[0] is XmlElement.PI)
    }

    @Test
    fun `XML stylesheet`() {
        val text =
            """
            <?xml-stylesheet type='text/xsl' href='foo.xsl'?>
            """
                .trimIndent()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        assertTrue(document.children[0] is XmlElement.PI)
    }

    @Test
    fun `nested XML inside of CDATA`() {
        val text =
            """
    <![CDATA[
      <note>
        <to>User</to>
        <from>Developer</from>
        <message>Welcome to XML!</message>
      </note>
    ]]>
        """
                .trim()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        val element = document.children[0]
        assertTrue(element is XmlElement.CDATA)
    }

    @Ignore
    @Test
    fun `XML1_1 tag names 1`() {
        assertTrue('_'.code.isNameStartChar())
        assertTrue("🌱"[0].code.isNameChar())

        val text =
            """
            <_🌱>This element name starts with an underscore followed by an emoji, which is valid in XML 1.1.</_🌱>
            """
                .trimIndent()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        println(document)
        assertTrue(document.children.size == 1)
        assertTrue(document.children[0] is XmlElement.Tag)
    }

    @Ignore
    @Test
    fun `XML1_1 tag names 2`() {
        val text =
            """
            <൫൬൭>Elements can have numeric names in scripts other than Latin.</൫൬൭>
            """
                .trimIndent()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertTrue(document.children.size == 1)
        assertTrue(document.children[0] is XmlElement.Tag)
    }

    @Test
    fun `named entity references`() {
        val text =
            """
            &amp;&lt;&gt;&quot;&apos;
        """
                .trim()
        val input = CharInput.withTextAndPosSpans(text)
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)
        assertEquals(5, document.children.size)
        var newText = ""
        for (t in document.children) {
            t as XmlElement.EntityRef
            newText += t.token.defaultResolvedEntity
        }
        assertEquals("&<>\"'", newText)
    }

    @Test
    fun `CDATA preserves embedded closing brackets`() {
        run {
            val tokens = scanAll("<![CDATA[A]B]]>")
            assertEquals(1, tokens.size)
            val cdata = tokens[0] as XmlToken.CDATA
            assertEquals("A]B", cdata.text.value)
        }

        run {
            val tokens = scanAll("<x><![CDATA[A]]]></x>")
            assertEquals(3, tokens.size)
            val cdata = tokens[1] as XmlToken.CDATA
            assertEquals("A]", cdata.text.value)
            val close = tokens[2] as XmlToken.ClosingTag
            assertEquals("x", close.name.value)
        }

        run {
            val tokens = scanAll("<![CDATA[A]]B]]>")
            assertEquals(1, tokens.size)
            val cdata = tokens[0] as XmlToken.CDATA
            assertEquals("A]]B", cdata.text.value)
        }
    }

    @Test
    fun `quoted XML attribute values preserve literal backslashes`() {
        val tokens = scanAll("""<item path="C:\new\test" single='a\tb\r\n\'/>""")
        assertEquals(1, tokens.size)
        val tag = tokens[0] as XmlToken.OpeningTag
        assertEquals(2, tag.attrs.size)
        assertEquals(XmlAttrValue.String("""C:\new\test"""), tag.attrs[0].value.value)
        assertEquals(XmlAttrValue.String("""a\tb\r\n\"""), tag.attrs[1].value.value)
    }

    @Test
    fun `numeric and unknown entity resolution handles supplementary code points and invalid values`() {
        val tokens =
            scanAll("&#x1F600;&#128512;&#000065;&#99999999999999;&#xD800;&#0;&foo;")
                .map { (it as XmlToken.EntityRef).defaultResolvedEntity }
        assertEquals(
            listOf(
                "\uD83D\uDE00",
                "\uD83D\uDE00",
                "A",
                "&#99999999999999;",
                "&#xD800;",
                "&#0;",
                "&foo;",
            ),
            tokens,
        )
    }

    @Test
    fun `test parser`() {
        val input =
            CharInput.withTextAndPosSpans(
                "a <b> c </b> d <!-- e -->" +
                    "f <g/> h <i></i> j </> <k attr=94.0/> <k a=9>" +
                    "<k a=true> <k a=b> <k attr='value'/> l" +
                    "<!----> <k/>"
            )
        val scanner = XmlScanner(input)
        val document = parseXmlDocument(scanner, TextAndPosSpan.spanLike)

        document.children.forEach { print(it) }
    }

}
