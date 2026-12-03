package com.jhappy.loveanyJ.reference

import com.intellij.openapi.util.TextRange
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.ElementManipulators
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiLiteralExpression
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiReferenceProvider
import com.intellij.psi.PsiReferenceRegistrar
import com.intellij.psi.ResolveResult
import com.intellij.util.ProcessingContext
import com.jhappy.loveanyJ.completion.LoveanyJPrefixMatcher
import com.jhappy.loveanyJ.properties.PropertiesLookup
import com.jhappy.loveanyJ.settings.LoveanyJSettingsState
import com.jhappy.loveanyJ.xml.XmlLookup

class LoveanyJReferenceContributor : PsiReferenceContributor() {

    override fun registerReferenceProviders(registrar: PsiReferenceRegistrar) {
        registrar.registerReferenceProvider(
            PlatformPatterns.psiElement(PsiLiteralExpression::class.java),
            object : PsiReferenceProvider() {
                override fun getReferencesByElement(
                    element: PsiElement,
                    context: ProcessingContext
                ): Array<PsiReference> {
                    val literal = element as? PsiLiteralExpression ?: return PsiReference.EMPTY_ARRAY
                    val queryText = extractLiteralValue(literal)
                    if (queryText.isEmpty()) return PsiReference.EMPTY_ARRAY

                    val state = LoveanyJSettingsState.getInstance(element.project).state
                    val range: TextRange = ElementManipulators.getValueTextRange(literal)
                    val refs = mutableListOf<PsiReference>()

                    if (state.enablePropertiesNavigation) {
                        refs += PropertyEntryReference(literal, range, queryText)
                    }
                    if (state.enableXmlNavigation) {
                        refs += XmlTargetReference(literal, range, queryText)
                    }

                    return refs.toTypedArray()
                }
            }
        )
    }

    private fun extractLiteralValue(literal: PsiLiteralExpression): String {
        val rawValue = literal.value as? String
        if (!rawValue.isNullOrEmpty()) {
            return rawValue
        }

        val fullText = literal.text
        val stripped = when {
            literal.isTextBlock && fullText.length >= 6 ->
                fullText.substring(3, fullText.length - 3)
            fullText.length >= 2 && fullText.startsWith("\"") && fullText.endsWith("\"") ->
                fullText.substring(1, fullText.length - 1)
            else -> fullText
        }
        return LoveanyJPrefixMatcher.unescapeJavaString(stripped)
    }

    private class PropertyEntryReference(
        element: PsiLiteralExpression,
        rangeInElement: TextRange,
        private val queryText: String
    ) : PsiPolyVariantReferenceBase<PsiLiteralExpression>(element, rangeInElement, true) {

        override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
            val project = element.project
            val matches = PropertiesLookup.findMatchingProperties(project, queryText)
            return matches.mapNotNull { prop ->
                val targetPsi = prop.psiElement ?: return@mapNotNull null
                SimpleResolveResult(targetPsi)
            }.toTypedArray()
        }

        override fun resolve(): PsiElement? {
            val results = multiResolve(false)
            return if (results.size == 1) results.first().element else null
        }
    }

    private class XmlTargetReference(
        element: PsiLiteralExpression,
        rangeInElement: TextRange,
        private val queryText: String
    ) : PsiPolyVariantReferenceBase<PsiLiteralExpression>(element, rangeInElement, true) {

        override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
            val project = element.project
            return XmlLookup.findMatchingTargets(project, queryText)
                .map { entry -> SimpleResolveResult(entry.targetElement) }
                .toTypedArray()
        }

        override fun resolve(): PsiElement? {
            val results = multiResolve(false)
            return if (results.size == 1) results.first().element else null
        }
    }

    private class SimpleResolveResult(
        private val myElement: PsiElement
    ) : ResolveResult {
        override fun getElement(): PsiElement = myElement
        override fun isValidResult(): Boolean = myElement.isValid
    }
}