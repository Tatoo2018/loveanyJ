package com.jhappy.loveanyJ.properties

import com.intellij.lang.properties.IProperty
import com.intellij.lang.properties.PropertiesFileType
import com.intellij.lang.properties.psi.PropertiesFile
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.jhappy.loveanyJ.settings.CompletionMatchMode
import com.jhappy.loveanyJ.settings.LoveanyJSettingsState
import com.jhappy.loveanyJ.settings.PropertySearchTarget

object PropertiesLookup {

    fun findConfiguredPropertiesFiles(project: Project): List<PropertiesFile> {
        if (DumbService.isDumb(project)) return emptyList()

        val state = LoveanyJSettingsState.getInstance(project).state
        val pathRegexes = compileRegexes(state.targetPropertiesPathRegexes)

        val scope = GlobalSearchScope.projectScope(project)
        val virtualFiles = FileTypeIndex.getFiles(PropertiesFileType.INSTANCE, scope)
        val psiManager = PsiManager.getInstance(project)

        return virtualFiles
            .asSequence()
            .filter { vFile -> matchesAnyPathRegex(project, vFile, pathRegexes) }
            .mapNotNull { vFile -> psiManager.findFile(vFile) as? PropertiesFile }
            .toList()
    }

    fun findConfiguredProperties(project: Project): List<IProperty> {
        if (DumbService.isDumb(project)) return emptyList()

        return findConfiguredPropertiesFiles(project)
            .flatMap { propFile -> propFile.properties }
            .filter { prop -> resolveLookupKey(prop) != null }
    }

    fun findMatchingProperties(project: Project, query: String): List<IProperty> {
        if (query.isEmpty()) return emptyList()
        val target = LoveanyJSettingsState.getInstance(project).state.propertySearchTarget

        return findConfiguredProperties(project).filter { prop ->
            val key = resolveLookupKey(prop)
            val value = prop.value
            when (target) {
                PropertySearchTarget.KEY -> key == query
                PropertySearchTarget.VALUE -> value == query
                PropertySearchTarget.BOTH -> key == query || value == query
            }
        }
    }

    fun findCandidateProperties(
        project: Project,
        prefix: String,
        matchMode: CompletionMatchMode,
        ignoreCase: Boolean = true
    ): List<IProperty> {
        val state = LoveanyJSettingsState.getInstance(project).state
        val target = state.propertySearchTarget

        return findConfiguredProperties(project).filter { prop ->
            val key = resolveLookupKey(prop)
            val value = prop.value

            val keyMatches = key != null && target != PropertySearchTarget.VALUE &&
                    matchesText(key, prefix, matchMode, ignoreCase)
            val valueMatches = value != null && target != PropertySearchTarget.KEY &&
                    matchesText(value, prefix, matchMode, ignoreCase)

            keyMatches || valueMatches
        }
    }

    fun formatEntryLabel(property: IProperty): String {
        val fileName = property.propertiesFile.name
        val key = property.key.orEmpty()
        val value = property.value.orEmpty()
        return "$fileName: $key=$value"
    }

    private fun matchesText(
        candidate: String,
        prefix: String,
        matchMode: CompletionMatchMode,
        ignoreCase: Boolean
    ): Boolean {
        if (prefix.isEmpty()) return true
        return when (matchMode) {
            CompletionMatchMode.PREFIX -> candidate.startsWith(prefix, ignoreCase = ignoreCase)
            CompletionMatchMode.CONTAINS -> candidate.contains(prefix, ignoreCase = ignoreCase)
        }
    }

    private fun resolveLookupKey(property: IProperty): String? {
        return property.unescapedKey ?: property.key
    }

    private fun compileRegexes(patterns: List<String>): List<Regex> =
        patterns.mapNotNull { pattern ->
            val trimmed = pattern.trim()
            if (trimmed.isEmpty()) null else runCatching { Regex(trimmed) }.getOrNull()
        }

    private fun matchesAnyPathRegex(
        project: Project,
        vFile: VirtualFile,
        regexes: List<Regex>
    ): Boolean {
        if (regexes.isEmpty()) return true

        val fullPath = vFile.path.replace('\\', '/')
        val basePath = project.basePath?.replace('\\', '/')?.trimEnd('/')
        val relativePath = if (!basePath.isNullOrEmpty() && fullPath.startsWith("$basePath/")) {
            fullPath.removePrefix("$basePath/")
        } else {
            null
        }

        return regexes.any { regex ->
            regex.containsMatchIn(fullPath) ||
                    (relativePath != null && regex.containsMatchIn(relativePath))
        }
    }
}