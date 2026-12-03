package com.jhappy.loveanyJ.settings

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.project.Project

enum class CompletionMatchMode(val label: String) {
    PREFIX("前方一致"),
    CONTAINS("一部一致（部分一致）")
}

enum class PropertySearchTarget(val label: String) {
    KEY("キーのみ（Key）"),
    VALUE("値のみ（Value）"),
    BOTH("どちらも（Key / Value）")
}

data class XmlPathXpathGroup(
    var pathRegex: String = "",
    var xpathExpressions: MutableList<String> = mutableListOf()
)

@Service(Service.Level.PROJECT)
@State(
    name = "LoveanyJSettingsState",
    storages = [Storage("loveanyjSettings.xml")]
)
class LoveanyJSettingsState : PersistentStateComponent<LoveanyJSettingsState.State> {

    data class State(
        var enablePropertiesCompletion: Boolean = true,
        var enablePropertiesNavigation: Boolean = true,
        var enableXmlCompletion: Boolean = true,
        var enableXmlNavigation: Boolean = true,

        var xmlCompletionMatchMode: CompletionMatchMode = CompletionMatchMode.PREFIX,
        var propertiesCompletionMatchMode: CompletionMatchMode = CompletionMatchMode.PREFIX,
        var propertySearchTarget: PropertySearchTarget = PropertySearchTarget.BOTH,

        // 1つのXMLパス正規表現に対して複数のXPath式を設定可能
        var xmlXpathGroups: MutableList<XmlPathXpathGroup> = mutableListOf(),

        // .properties用（ファイルパス正規表現のみ）
        var targetPropertiesPathRegexes: MutableList<String> = mutableListOf()
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state

        myState.xmlXpathGroups = myState.xmlXpathGroups
            .mapNotNull { group ->
                val regex = group.pathRegex.trim()
                val exprs = normalizeList(group.xpathExpressions)
                if (regex.isEmpty() && exprs.isEmpty()) null
                else XmlPathXpathGroup(pathRegex = regex, xpathExpressions = exprs)
            }
            .toMutableList()

        myState.targetPropertiesPathRegexes = normalizeList(myState.targetPropertiesPathRegexes)
    }

    private fun normalizeList(raw: MutableList<String>?): MutableList<String> =
        raw.orEmpty()
            .mapNotNull { it?.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toMutableList()

    companion object {
        fun getInstance(project: Project): LoveanyJSettingsState {
            return project.getService(LoveanyJSettingsState::class.java)
        }
    }
}