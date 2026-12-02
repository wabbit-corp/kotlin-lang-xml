package one.wabbit.lang.xml

import kotlinx.serialization.Serializable

@Serializable
data class XmlExpandedName(
    val namespaceUri: String?,
    val localName: String,
)

@Serializable
data class XmlNamespaceScope(
    val defaultNamespaceUri: String? = null,
    val prefixes: Map<String, String> = emptyMap(),
) {
    /**
     * Returns a child scope updated with `xmlns` / `xmlns:prefix` declarations on [tag] (decoded
     * via XML 1.0 attribute decoding).
     *
     * Per W3C Namespaces in XML 1.0 §6.2:
     * - `xmlns=""` unbinds the default namespace (`defaultNamespaceUri = null`).
     * - `xmlns:prefix=""` unbinds `prefix`.
     * - Reserved `xml` and `xmlns` prefix bindings are never overwritten.
     */
    fun enter(tag: XmlElement.Tag<*>): XmlNamespaceScope {
        var newDefault = defaultNamespaceUri
        var newPrefixes: MutableMap<String, String>? = null

        for (attr in tag.attrs) {
            val attrName = attr.name.value
            if (attrName == "xmlns") {
                val uri = attr.value.value.decodeString()
                newDefault = uri.ifEmpty { null }
            } else if (attrName.startsWith("xmlns:")) {
                val prefix = attrName.substring(6)
                if (prefix.isEmpty() || prefix == "xml" || prefix == "xmlns") continue
                val uri = attr.value.value.decodeString()
                if (newPrefixes == null) {
                    newPrefixes = LinkedHashMap(prefixes)
                }
                if (uri.isEmpty()) {
                    newPrefixes.remove(prefix)
                } else {
                    newPrefixes[prefix] = uri
                }
            }
        }

        if (newDefault == defaultNamespaceUri && newPrefixes == null) {
            return this
        }
        return XmlNamespaceScope(
            defaultNamespaceUri = newDefault,
            prefixes = newPrefixes ?: prefixes,
        )
    }

    /** W3C Namespaces in XML 1.0 §6.2: unprefixed elements inherit [defaultNamespaceUri]. */
    fun resolveElementName(tag: XmlElement.Tag<*>): XmlExpandedName =
        resolveElementName(tag.name)

    /** Resolves a raw qualified element name (`prefix:local` or `local`) in this scope. */
    fun resolveElementName(qualifiedName: String): XmlExpandedName {
        val colon = qualifiedName.indexOf(':')
        return if (colon < 0) {
            XmlExpandedName(defaultNamespaceUri, qualifiedName)
        } else {
            val prefix = qualifiedName.substring(0, colon)
            val local = qualifiedName.substring(colon + 1)
            XmlExpandedName(prefixes[prefix], local)
        }
    }

    /**
     * W3C Namespaces in XML 1.0 §6.2: unprefixed attributes do not inherit [defaultNamespaceUri]
     * and resolve with `namespaceUri = null` (except `xmlns`, which is in [XMLNS_NAMESPACE_URI]).
     */
    fun resolveAttributeName(attr: XmlAttr<*>): XmlExpandedName =
        resolveAttributeName(attr.name.value)

    /** Resolves a raw qualified attribute name (`prefix:local` or `local`) in this scope. */
    fun resolveAttributeName(qualifiedName: String): XmlExpandedName {
        if (qualifiedName == "xmlns") {
            return XmlExpandedName(XMLNS_NAMESPACE_URI, "xmlns")
        }
        val colon = qualifiedName.indexOf(':')
        return if (colon < 0) {
            XmlExpandedName(null, qualifiedName)
        } else {
            val prefix = qualifiedName.substring(0, colon)
            val local = qualifiedName.substring(colon + 1)
            XmlExpandedName(prefixes[prefix], local)
        }
    }

    companion object {
        const val XML_NAMESPACE_URI: String = "http://www.w3.org/XML/1998/namespace"
        const val XMLNS_NAMESPACE_URI: String = "http://www.w3.org/2000/xmlns/"

        val Root: XmlNamespaceScope =
            XmlNamespaceScope(
                defaultNamespaceUri = null,
                prefixes =
                    mapOf(
                        "xml" to XML_NAMESPACE_URI,
                        "xmlns" to XMLNS_NAMESPACE_URI,
                    ),
            )
    }
}

/**
 * Finds the first attribute on this tag matching ([namespaceUri], [localName]) under [scope].
 *
 * Declarations on this tag are applied automatically (idempotent if [scope] already entered this
 * tag).
 */
fun <Span> XmlElement.Tag<Span>.attr(
    scope: XmlNamespaceScope,
    namespaceUri: String?,
    localName: String,
): XmlAttr<Span>? {
    val activeScope = scope.enter(this)
    val expected = XmlExpandedName(namespaceUri, localName)
    return attrs.firstOrNull { activeScope.resolveAttributeName(it) == expected }
}

/**
 * Returns direct child tags matching ([namespaceUri], [localName]) under [scope].
 *
 * Declarations on this tag and on each child tag are applied per W3C Namespaces in XML 1.0 §6.1.
 */
fun <Span> XmlElement.Tag<Span>.childTags(
    scope: XmlNamespaceScope,
    namespaceUri: String?,
    localName: String,
): List<XmlElement.Tag<Span>> {
    val activeScope = scope.enter(this)
    val expected = XmlExpandedName(namespaceUri, localName)
    return childTags().filter { child ->
        activeScope.enter(child).resolveElementName(child) == expected
    }
}
