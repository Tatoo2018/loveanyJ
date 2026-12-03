package com.jhappy.loveanyJ.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.openapi.util.IconLoader
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.PsiLiteralExpression
import com.intellij.util.ProcessingContext
import com.jhappy.loveanyJ.properties.PropertiesLookup
import com.jhappy.loveanyJ.settings.LoveanyJSettingsState
import com.jhappy.loveanyJ.settings.PropertySearchTarget
import com.jhappy.loveanyJ.xml.XmlLookup
import javax.swing.Icon

class LoveanyJCompletionContributor : CompletionContributor() {

    private val propertiesIcon: Icon =
        IconLoader.findIcon("/icons/properties-icon.svg", LoveanyJCompletionContributor::class.java)
            ?: AllIcons.FileTypes.Properties

    private val xmlIcon: Icon = AllIcons.FileTypes.Xml

    init {
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().inside(PsiLiteralExpression::class.java),
            object : CompletionProvider<CompletionParameters>() {
                override fun addCompletions(
                    parameters: CompletionParameters,
                    context: ProcessingContext,
                    resultSet: CompletionResultSet
                ) {
                    val position = parameters.position
                    val project = position.project
                    val state = LoveanyJSettingsState.getInstance(project).state

                    if (!state.enablePropertiesCompletion && !state.enableXmlCompletion) {
                        return
                    }

                    val prefix = LoveanyJPrefixMatcher.extractLiteralPrefix(parameters)

                    if (state.enablePropertiesCompletion) {
                        val propResultSet = if (prefix.isNotEmpty()) {
                            resultSet.withPrefixMatcher(
                                LoveanyJPrefixMatcher(
                                    prefix = prefix,
                                    matchMode = state.propertiesCompletionMatchMode,
                                    ignoreCase = true
                                )
                            )
                        } else {
                            resultSet
                        }

                        for (property in PropertiesLookup.findConfiguredProperties(project)) {
                            val rawKey = property.key ?: continue
                            val plainKey = property.unescapedKey ?: rawKey
                            val value = property.value.orEmpty()
                            val fileName = property.propertiesFile.name

                            var builder = LookupElementBuilder.create(plainKey)
                                .withLookupString(plainKey)
                                .withLookupString(rawKey)
                                .withIcon(propertiesIcon)
                                .withTypeText("Properties", true)
                                .withTailText("  [$fileName: $rawKey=$value]", true)

                            if (value.isNotEmpty() && state.propertySearchTarget != PropertySearchTarget.KEY) {
                                builder = builder.withLookupString(value)
                            }

                            propResultSet.addElement(builder)
                        }
                    }

                    if (state.enableXmlCompletion) {
                        val xmlResultSet = if (prefix.isNotEmpty()) {
                            resultSet.withPrefixMatcher(
                                LoveanyJPrefixMatcher(
                                    prefix = prefix,
                                    matchMode = state.xmlCompletionMatchMode,
                                    ignoreCase = true
                                )
                            )
                        } else {
                            resultSet
                        }

                        for (entry in XmlLookup.findAllCandidates(project)) {
                            xmlResultSet.addElement(
                                LookupElementBuilder.create(entry.value)
                                    .withPresentableText("[XML] ${entry.value}")
                                    .withLookupString(entry.value)
                                    .withIcon(xmlIcon)
                                    .withTypeText("XML", true)
                                    .withTailText("  [${entry.detailLabel}]", true)
                            )
                        }
                    }
                }
            }
        )
    }
}