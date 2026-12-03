package com.jhappy.loveanyJ.xml

import com.intellij.ide.highlighter.XmlFileType
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.xml.XmlAttribute
import com.intellij.psi.xml.XmlAttributeValue
import com.intellij.psi.xml.XmlFile
import com.intellij.psi.xml.XmlTag

data class AttributeEntry(
    val value: String,
    val attributeName: String,
    val tagName: String,
    val fileName: String,
    val valueElement: XmlAttributeValue
)

object XmlAttributeLookup {

    /**
     * プロジェクト内のXMLから、指定した属性名群（例: setOf("id", "name")）の属性値を収集する
     * requiredRootTagName を指定すると、そのルートタグを持つXMLだけに絞れる
     */
    fun findAttributeEntries(
        project: Project,
        attributeNames: Set<String> = setOf("id", "name"),
        requiredRootTagName: String? = null
    ): List<AttributeEntry> {
        if (DumbService.isDumb(project) || attributeNames.isEmpty()) return emptyList()

        val scope = GlobalSearchScope.projectScope(project)
        val virtualFiles = FileTypeIndex.getFiles(XmlFileType.INSTANCE, scope)
        val psiManager = PsiManager.getInstance(project)

        val entries = mutableListOf<AttributeEntry>()

        for (vFile in virtualFiles) {
            val xmlFile = psiManager.findFile(vFile) as? XmlFile ?: continue
            if (requiredRootTagName != null && xmlFile.rootTag?.localName != requiredRootTagName) {
                continue
            }

            val tags = PsiTreeUtil.findChildrenOfType(xmlFile, XmlTag::class.java)
            for (tag in tags) {
                for (attrName in attributeNames) {
                    val attr: XmlAttribute = tag.getAttribute(attrName) ?: continue
                    val attrValueElem: XmlAttributeValue = attr.valueElement ?: continue
                    val rawValue = attrValueElem.value
                    if (rawValue.isEmpty()) continue

                    entries += AttributeEntry(
                        value = rawValue,
                        attributeName = attrName,
                        tagName = tag.localName,
                        fileName = xmlFile.name,
                        valueElement = attrValueElem
                    )
                }
            }
        }

        return entries
    }

    /**
     * 指定した属性値に一致する XmlAttributeValue を検索する
     */
    fun findAttributeValues(
        project: Project,
        targetValue: String,
        attributeNames: Set<String> = setOf("id", "name"),
        requiredRootTagName: String? = null
    ): List<XmlAttributeValue> {
        if (targetValue.isEmpty()) return emptyList()
        return findAttributeEntries(project, attributeNames, requiredRootTagName)
            .filter { it.value == targetValue }
            .map { it.valueElement }
    }
}