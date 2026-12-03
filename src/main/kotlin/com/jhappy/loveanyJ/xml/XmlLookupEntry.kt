package com.jhappy.loveanyJ.xml

import com.intellij.ide.highlighter.XmlFileType
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.xml.XmlFile
import com.intellij.psi.xml.XmlTag
import com.jhappy.loveanyJ.settings.LoveanyJSettingsState
import com.jhappy.loveanyJ.settings.XmlPathXpathGroup
import org.w3c.dom.Attr
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import org.w3c.dom.Text
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.xpath.XPathConstants
import javax.xml.xpath.XPathExpression
import javax.xml.xpath.XPathFactory

data class XmlLookupEntry(
    val value: String,
    val detailLabel: String,
    val fileName: String,
    val targetElement: PsiElement
)

object XmlLookup {

    private val xpathFactory = XPathFactory.newInstance()

    fun findAllCandidates(project: Project): List<XmlLookupEntry> {
        if (DumbService.isDumb(project)) return emptyList()

        val groups = LoveanyJSettingsState.getInstance(project).state.xmlXpathGroups
        if (groups.isEmpty()) return emptyList()

        val compiledGroups = compileXpathGroups(groups)
        if (compiledGroups.isEmpty()) return emptyList()

        val scope = GlobalSearchScope.projectScope(project)
        val virtualFiles = FileTypeIndex.getFiles(XmlFileType.INSTANCE, scope)
        val psiManager = PsiManager.getInstance(project)

        val results = mutableListOf<XmlLookupEntry>()

        for (vFile in virtualFiles) {
            val matchedExpressions = compiledGroups
                .filter { matchesPath(project, vFile, it.pathRegex) }
                .flatMap { it.expressions }

            if (matchedExpressions.isEmpty()) continue

            val xmlFile = psiManager.findFile(vFile) as? XmlFile ?: continue
            val domDoc = parseDomSafely(xmlFile.text) ?: continue
            val psiTags by lazy(LazyThreadSafetyMode.NONE) {
                PsiTreeUtil.findChildrenOfType(xmlFile, XmlTag::class.java)
            }

            collectFromXpath(xmlFile, psiTags, domDoc, matchedExpressions, results)
        }

        return results.distinctBy {
            "${it.value}|${it.fileName}|${it.targetElement.textRange.startOffset}"
        }
    }

    fun findMatchingTargets(project: Project, queryText: String): List<XmlLookupEntry> {
        if (queryText.isEmpty()) return emptyList()
        return findAllCandidates(project).filter { it.value == queryText }
    }

    private fun collectFromXpath(
        xmlFile: XmlFile,
        psiTags: Collection<XmlTag>,
        domDoc: Document,
        expressions: List<CompiledXpathExpression>,
        out: MutableList<XmlLookupEntry>
    ) {
        val claimedTargets = mutableSetOf<Int>()

        for (expr in expressions) {
            val nodeList = runCatching {
                expr.compiled.evaluate(domDoc, XPathConstants.NODESET) as? NodeList
            }.getOrNull() ?: continue

            for (i in 0 until nodeList.length) {
                val node = nodeList.item(i) ?: continue
                val entry = resolveDomNodeToEntry(node, expr.rawXpath, xmlFile.name, psiTags, claimedTargets)
                if (entry != null) {
                    claimedTargets += entry.targetElement.textRange.startOffset
                    out += entry
                }
            }
        }
    }

    private fun resolveDomNodeToEntry(
        node: Node,
        rawXpath: String,
        fileName: String,
        psiTags: Collection<XmlTag>,
        claimedOffsets: Set<Int>
    ): XmlLookupEntry? {
        return when (node) {
            is Attr -> {
                val ownerTagName = node.ownerElement?.tagName ?: ""
                val attrName = node.name
                val attrValue = node.value.orEmpty()
                if (attrValue.isEmpty()) return null

                val matchingElements = psiTags.mapNotNull { tag ->
                    if (tag.localName != ownerTagName) return@mapNotNull null
                    tag.getAttribute(attrName)?.valueElement?.takeIf { it.value == attrValue }
                }
                val psiAttrVal = matchingElements.firstOrNull { it.textRange.startOffset !in claimedOffsets }
                    ?: matchingElements.firstOrNull()
                    ?: return null

                XmlLookupEntry(
                    value = attrValue,
                    detailLabel = "$fileName: <$ownerTagName $attrName=\"$attrValue\"> ($rawXpath)",
                    fileName = fileName,
                    targetElement = psiAttrVal
                )
            }

            is Element -> {
                val tagName = node.tagName
                val matchingTags = psiTags.filter { it.localName == tagName }
                val psiTag = matchingTags.firstOrNull { it.textRange.startOffset !in claimedOffsets }
                    ?: matchingTags.firstOrNull()
                    ?: return null

                XmlLookupEntry(
                    value = tagName,
                    detailLabel = "$fileName: <$tagName> ($rawXpath)",
                    fileName = fileName,
                    targetElement = psiTag
                )
            }

            is Text -> {
                val textValue = node.textContent?.trim().orEmpty()
                if (textValue.isEmpty()) return null

                val ownerElement = node.parentNode as? Element
                val ownerTagName = ownerElement?.tagName ?: ""

                val matchingTags = psiTags.filter { tag ->
                    tag.localName == ownerTagName && tag.value.trimmedText == textValue
                }
                val matchedTag = matchingTags.firstOrNull { it.textRange.startOffset !in claimedOffsets }
                    ?: matchingTags.firstOrNull()
                    ?: return null

                val targetPsi: PsiElement = matchedTag.value.textElements.firstOrNull() ?: matchedTag

                XmlLookupEntry(
                    value = textValue,
                    detailLabel = "$fileName: <$ownerTagName>$textValue</$ownerTagName> ($rawXpath)",
                    fileName = fileName,
                    targetElement = targetPsi
                )
            }

            else -> null
        }
    }

    private fun compileXpathGroups(groups: List<XmlPathXpathGroup>): List<CompiledXpathGroup> {
        return groups.mapNotNull { group ->
            val pathRegex = if (group.pathRegex.isBlank()) {
                null
            } else {
                runCatching { Regex(group.pathRegex.trim()) }.getOrNull()
            }
            val expressions = group.xpathExpressions
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .mapNotNull { rawXpath ->
                    runCatching { xpathFactory.newXPath().compile(rawXpath) }
                        .getOrNull()
                        ?.let { CompiledXpathExpression(rawXpath, it) }
                }
            if (expressions.isEmpty()) null else CompiledXpathGroup(pathRegex, expressions)
        }
    }

    private fun parseDomSafely(xmlText: String): Document? {
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(xmlText)))
        }.getOrNull()
    }

    private fun matchesPath(project: Project, vFile: VirtualFile, regex: Regex?): Boolean {
        if (regex == null) return true
        val fullPath = vFile.path.replace('\\', '/')
        val basePath = project.basePath?.replace('\\', '/')?.trimEnd('/')
        val relativePath = if (!basePath.isNullOrEmpty() && fullPath.startsWith("$basePath/")) {
            fullPath.removePrefix("$basePath/")
        } else {
            null
        }
        return regex.containsMatchIn(fullPath) ||
                (relativePath != null && regex.containsMatchIn(relativePath))
    }

    private data class CompiledXpathGroup(
        val pathRegex: Regex?,
        val expressions: List<CompiledXpathExpression>
    )

    private data class CompiledXpathExpression(
        val rawXpath: String,
        val compiled: XPathExpression
    )
}