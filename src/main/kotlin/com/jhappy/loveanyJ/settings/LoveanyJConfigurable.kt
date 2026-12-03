package com.jhappy.loveanyJ.settings

import com.intellij.icons.AllIcons
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.IconLoader
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTabbedPane
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.FormBuilder
import java.awt.Dimension
import java.awt.Font
import java.util.regex.PatternSyntaxException
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.ListSelectionModel
import javax.swing.table.DefaultTableModel
import javax.xml.xpath.XPathFactory

class LoveanyJConfigurable(private val project: Project) : Configurable {

    private var mainPanel: JPanel? = null

    private val pluginIcon: Icon =
        IconLoader.getIcon(
            "/icons/plugin-icon.svg",
            LoveanyJConfigurable::class.java
        )

    private val propertiesIcon: Icon =
        IconLoader.getIcon(
            "/icons/properties-icon.svg",
            LoveanyJConfigurable::class.java
        )

    private val propCompletionCheckBox =
        JBCheckBox(LoveanyJBundle.message("checkbox.prop.completion"))
    private val propNavigationCheckBox =
        JBCheckBox(LoveanyJBundle.message("checkbox.prop.navigation"))
    private val xmlCompletionCheckBox =
        JBCheckBox(LoveanyJBundle.message("checkbox.xml.completion"))
    private val xmlNavigationCheckBox =
        JBCheckBox(LoveanyJBundle.message("checkbox.xml.navigation"))

    private val xmlMatchModeComboBox = createMatchModeComboBox()
    private val propMatchModeComboBox = createMatchModeComboBox()

    private val propertySearchTargetComboBox = ComboBox(PropertySearchTarget.entries.toTypedArray()).apply {
        renderer = object : SimpleListCellRenderer<PropertySearchTarget>() {
            override fun customize(
                list: JList<out PropertySearchTarget>,
                value: PropertySearchTarget?,
                index: Int,
                selected: Boolean,
                hasFocus: Boolean
            ) {
                text = when (value) {
                    null -> ""
                    PropertySearchTarget.KEY -> LoveanyJBundle.message("search.target.key")
                    PropertySearchTarget.VALUE -> LoveanyJBundle.message("search.target.value")
                    PropertySearchTarget.BOTH -> LoveanyJBundle.message("search.target.both")
                    else -> value.label
                }
            }
        }
    }

    // XML パス正規表現ごとの XPath 式グループ
    private val workingXmlGroups = mutableListOf<XmlPathXpathGroup>()
    private var updatingXpathTable = false

    private val xmlPathModel =
        SingleColumnTableModel(LoveanyJBundle.message("column.xml.path.regex"))
    private val xmlPathTable = createConfiguredTable(xmlPathModel)

    private val xmlXpathExprModel =
        SingleColumnTableModel(LoveanyJBundle.message("column.xpath"))
    private val xmlXpathExprTable = createConfiguredTable(xmlXpathExprModel)

    // .properties 用（パス正規表現のみ）
    private val propPathModel =
        SingleColumnTableModel(LoveanyJBundle.message("column.path.regex"))
    private val propPathTable = createConfiguredTable(propPathModel)

    override fun getDisplayName(): String = LoveanyJBundle.message("settings.display.name")

    override fun createComponent(): JComponent {
        val headerLabel = JBLabel(LoveanyJBundle.message("settings.display.name")).apply {
            icon = pluginIcon
            font = font.deriveFont(Font.BOLD, font.size + 2f)
        }

        val generalTab = FormBuilder.createFormBuilder()
            .addComponent(JBLabel(LoveanyJBundle.message("label.general.overview")))
            .addComponentFillVertically(JPanel(), 0)
            .panel

        xmlPathTable.selectionModel.addListSelectionListener { e ->
            if (e.valueIsAdjusting || updatingXpathTable) return@addListSelectionListener
            syncXpathTableFromSelectedGroup()
        }

        val xmlPathPanel = ToolbarDecorator.createDecorator(xmlPathTable)
            .setAddAction { addXmlPathGroup() }
            .setEditAction { editXmlPathGroup() }
            .setRemoveAction { removeXmlPathGroup() }
            .disableUpDownActions()
            .createPanel()

        val xmlXpathExprPanel = ToolbarDecorator.createDecorator(xmlXpathExprTable)
            .setAddAction { addXpathExpression() }
            .setEditAction { editXpathExpression() }
            .setRemoveAction { removeXpathExpression() }
            .disableUpDownActions()
            .createPanel()

        val xmlSamplesTable = createSelectableSampleTable(
            rows = listOf(
                arrayOf(
                    LoveanyJBundle.message("sample.xml.section.path"),
                    LoveanyJBundle.message("sample.xml.all"),
                    """.*\.xml$"""
                ),
                arrayOf(
                    LoveanyJBundle.message("sample.xml.section.path"),
                    LoveanyJBundle.message("sample.xml.folder"),
                    """src/main/resources/config/.*\.xml$"""
                ),
                arrayOf(
                    LoveanyJBundle.message("sample.xml.section.xpath"),
                    LoveanyJBundle.message("sample.xml.xpath.attr"),
                    """//datasource/@id"""
                ),
                arrayOf(
                    LoveanyJBundle.message("sample.xml.section.xpath"),
                    LoveanyJBundle.message("sample.xml.xpath.tag"),
                    """//bean"""
                ),
                arrayOf(
                    LoveanyJBundle.message("sample.xml.section.xpath"),
                    LoveanyJBundle.message("sample.xml.xpath.text"),
                    """//property/text()"""
                )
            )
        )

        val xmlTab = FormBuilder.createFormBuilder()
            .addComponent(xmlCompletionCheckBox)
            .addComponent(xmlNavigationCheckBox)
            .addLabeledComponent(
                JBLabel(LoveanyJBundle.message("label.match.mode")),
                xmlMatchModeComboBox,
                1,
                false
            )
            .addSeparator(6)
            .addLabeledComponent(
                JBLabel(LoveanyJBundle.message("label.xml.path.regex")),
                xmlPathPanel,
                1,
                true
            )
            .addLabeledComponent(
                JBLabel(LoveanyJBundle.message("label.xml.xpath.expressions")),
                xmlXpathExprPanel,
                1,
                true
            )
            .addComponent(JBLabel(LoveanyJBundle.message("label.xml.samples")))
            .addComponent(xmlSamplesTable)
            .addComponentFillVertically(JPanel(), 0)
            .panel

        val propSamplesTable = createSelectableSampleTable(
            rows = listOf(
                arrayOf(
                    LoveanyJBundle.message("sample.prop.section.path"),
                    LoveanyJBundle.message("sample.prop.all"),
                    """\.properties$"""
                ),
                arrayOf(
                    LoveanyJBundle.message("sample.prop.section.path"),
                    LoveanyJBundle.message("sample.prop.folder"),
                    """src/main/resources/messages/.*\.properties$"""
                )
            )
        )

        val propertiesTab = FormBuilder.createFormBuilder()
            .addComponent(propCompletionCheckBox)
            .addComponent(propNavigationCheckBox)
            .addLabeledComponent(
                JBLabel(LoveanyJBundle.message("label.match.mode")),
                propMatchModeComboBox,
                1,
                false
            )
            .addLabeledComponent(
                JBLabel(LoveanyJBundle.message("label.prop.search.target")),
                propertySearchTargetComboBox,
                1,
                false
            )
            .addSeparator(6)
            .addLabeledComponent(
                JBLabel(LoveanyJBundle.message("label.prop.path.regex")),
                createSimpleTablePanel(
                    table = propPathTable,
                    model = propPathModel,
                    addTitle = LoveanyJBundle.message("dialog.prop.path.add.title"),
                    addHint = LoveanyJBundle.message("dialog.prop.path.add.hint"),
                    editTitle = LoveanyJBundle.message("dialog.prop.path.edit.title")
                ),
                1,
                true
            )
            .addComponent(JBLabel(LoveanyJBundle.message("label.prop.samples")))
            .addComponent(propSamplesTable)
            .addComponentFillVertically(JPanel(), 0)
            .panel

        val tabbedPane = JBTabbedPane().apply {
            addTab(LoveanyJBundle.message("tab.general"), AllIcons.FileTypes.Properties, generalTab)
            addTab(LoveanyJBundle.message("tab.xml"), AllIcons.FileTypes.Xml, xmlTab)
            addTab(LoveanyJBundle.message("tab.properties"), propertiesIcon, propertiesTab)
        }

        val rootPanel = FormBuilder.createFormBuilder()
            .addComponent(headerLabel)
            .addSeparator(6)
            .addComponent(tabbedPane, 1)
            .panel

        mainPanel = rootPanel
        reset()
        return rootPanel
    }

    private fun createMatchModeComboBox(): ComboBox<CompletionMatchMode> =
        ComboBox(CompletionMatchMode.entries.toTypedArray()).apply {
            renderer = object : SimpleListCellRenderer<CompletionMatchMode>() {
                override fun customize(
                    list: JList<out CompletionMatchMode>,
                    value: CompletionMatchMode?,
                    index: Int,
                    selected: Boolean,
                    hasFocus: Boolean
                ) {
                    text = when (value) {
                        null -> ""
                        CompletionMatchMode.PREFIX -> LoveanyJBundle.message("match.mode.prefix")
                        CompletionMatchMode.CONTAINS -> LoveanyJBundle.message("match.mode.contains")
                        else -> value.label
                    }
                }
            }
        }

    private fun createSelectableSampleTable(rows: List<Array<Any>>): JBTable {
        val columnNames = arrayOf<Any>(
            LoveanyJBundle.message("sample.table.column.category"),
            LoveanyJBundle.message("sample.table.column.usage"),
            LoveanyJBundle.message("sample.table.column.pattern")
        )
        val model = object : DefaultTableModel(columnNames, 0) {
            override fun isCellEditable(row: Int, column: Int): Boolean = false
        }
        for (row in rows) {
            model.addRow(row)
        }
        return JBTable(model).apply {
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
            tableHeader.reorderingAllowed = false
            cellSelectionEnabled = true
            rowSelectionAllowed = true
            columnSelectionAllowed = true
            rowHeight = 22
            font = Font(Font.MONOSPACED, Font.PLAIN, font.size)
            preferredScrollableViewportSize = Dimension(0, rowHeight * (rows.size + 1))
        }
    }

    override fun isModified(): Boolean {
        val state = LoveanyJSettingsState.getInstance(project).state
        val selectedXmlMode = xmlMatchModeComboBox.item ?: CompletionMatchMode.PREFIX
        val selectedPropMode = propMatchModeComboBox.item ?: CompletionMatchMode.PREFIX
        val selectedTarget = propertySearchTargetComboBox.item ?: PropertySearchTarget.BOTH

        return propCompletionCheckBox.isSelected != state.enablePropertiesCompletion ||
                propNavigationCheckBox.isSelected != state.enablePropertiesNavigation ||
                xmlCompletionCheckBox.isSelected != state.enableXmlCompletion ||
                xmlNavigationCheckBox.isSelected != state.enableXmlNavigation ||
                selectedXmlMode != state.xmlCompletionMatchMode ||
                selectedPropMode != state.propertiesCompletionMatchMode ||
                selectedTarget != state.propertySearchTarget ||
                normalizedWorkingXmlGroups() != state.xmlXpathGroups ||
                currentItems(propPathModel) != state.targetPropertiesPathRegexes
    }

    @Throws(ConfigurationException::class)
    override fun apply() {
        val groups = normalizedWorkingXmlGroups()
        validateXmlGroups(groups)

        val propPaths = currentItems(propPathModel)
        validateRegexes(propPaths, LoveanyJBundle.message("validation.target.prop.path.regex"))

        val state = LoveanyJSettingsState.getInstance(project).state
        state.enablePropertiesCompletion = propCompletionCheckBox.isSelected
        state.enablePropertiesNavigation = propNavigationCheckBox.isSelected
        state.enableXmlCompletion = xmlCompletionCheckBox.isSelected
        state.enableXmlNavigation = xmlNavigationCheckBox.isSelected
        state.xmlCompletionMatchMode = xmlMatchModeComboBox.item ?: CompletionMatchMode.PREFIX
        state.propertiesCompletionMatchMode = propMatchModeComboBox.item ?: CompletionMatchMode.PREFIX
        state.propertySearchTarget = propertySearchTargetComboBox.item ?: PropertySearchTarget.BOTH

        state.xmlXpathGroups = groups.toMutableList()
        state.targetPropertiesPathRegexes = propPaths.toMutableList()
    }

    override fun reset() {
        val state = LoveanyJSettingsState.getInstance(project).state
        propCompletionCheckBox.isSelected = state.enablePropertiesCompletion
        propNavigationCheckBox.isSelected = state.enablePropertiesNavigation
        xmlCompletionCheckBox.isSelected = state.enableXmlCompletion
        xmlNavigationCheckBox.isSelected = state.enableXmlNavigation
        xmlMatchModeComboBox.item = state.xmlCompletionMatchMode
        propMatchModeComboBox.item = state.propertiesCompletionMatchMode
        propertySearchTargetComboBox.item = state.propertySearchTarget

        workingXmlGroups.clear()
        for (group in state.xmlXpathGroups) {
            workingXmlGroups += XmlPathXpathGroup(
                pathRegex = group.pathRegex,
                xpathExpressions = group.xpathExpressions.toMutableList()
            )
        }

        updatingXpathTable = true
        try {
            xmlPathModel.setItems(workingXmlGroups.map { it.pathRegex })
            if (workingXmlGroups.isNotEmpty()) {
                xmlPathTable.setRowSelectionInterval(0, 0)
                xmlXpathExprModel.setItems(workingXmlGroups[0].xpathExpressions)
            } else {
                xmlXpathExprModel.setItems(emptyList())
            }
        } finally {
            updatingXpathTable = false
        }

        propPathModel.setItems(state.targetPropertiesPathRegexes)
    }

    override fun disposeUIResources() {
        mainPanel = null
    }

    private fun syncXpathTableFromSelectedGroup() {
        val row = xmlPathTable.selectedRow
        updatingXpathTable = true
        try {
            if (row in workingXmlGroups.indices) {
                xmlXpathExprModel.setItems(workingXmlGroups[row].xpathExpressions)
            } else {
                xmlXpathExprModel.setItems(emptyList())
            }
        } finally {
            updatingXpathTable = false
        }
    }

    private fun addXmlPathGroup() {
        val input = Messages.showInputDialog(
            project,
            LoveanyJBundle.message("dialog.xml.group.add.hint"),
            LoveanyJBundle.message("dialog.xml.group.add.title"),
            Messages.getQuestionIcon()
        ) ?: return
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        workingXmlGroups += XmlPathXpathGroup(pathRegex = trimmed, xpathExpressions = mutableListOf())
        updatingXpathTable = true
        try {
            xmlPathModel.setItems(workingXmlGroups.map { it.pathRegex })
            val newIndex = workingXmlGroups.lastIndex
            xmlPathTable.setRowSelectionInterval(newIndex, newIndex)
            xmlXpathExprModel.setItems(workingXmlGroups[newIndex].xpathExpressions)
        } finally {
            updatingXpathTable = false
        }
    }

    private fun editXmlPathGroup() {
        val row = xmlPathTable.selectedRow
        if (row !in workingXmlGroups.indices) return

        val current = workingXmlGroups[row].pathRegex
        val input = Messages.showInputDialog(
            project,
            LoveanyJBundle.message("dialog.xml.group.edit.message"),
            LoveanyJBundle.message("dialog.xml.group.edit.title"),
            Messages.getQuestionIcon(),
            current,
            null
        ) ?: return
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        workingXmlGroups[row].pathRegex = trimmed
        xmlPathModel.setValueAt(trimmed, row, 0)
    }

    private fun removeXmlPathGroup() {
        val row = xmlPathTable.selectedRow
        if (row !in workingXmlGroups.indices) return

        workingXmlGroups.removeAt(row)
        updatingXpathTable = true
        try {
            xmlPathModel.setItems(workingXmlGroups.map { it.pathRegex })
            if (workingXmlGroups.isNotEmpty()) {
                val nextIndex = row.coerceAtMost(workingXmlGroups.lastIndex)
                xmlPathTable.setRowSelectionInterval(nextIndex, nextIndex)
                xmlXpathExprModel.setItems(workingXmlGroups[nextIndex].xpathExpressions)
            } else {
                xmlXpathExprModel.setItems(emptyList())
            }
        } finally {
            updatingXpathTable = false
        }
    }

    private fun addXpathExpression() {
        val groupIndex = xmlPathTable.selectedRow
        if (groupIndex !in workingXmlGroups.indices) {
            Messages.showWarningDialog(
                project,
                LoveanyJBundle.message("dialog.xpath.select.group.message"),
                LoveanyJBundle.message("dialog.xpath.expr.add.title")
            )
            return
        }

        val input = Messages.showInputDialog(
            project,
            LoveanyJBundle.message("dialog.xpath.expr.add.message"),
            LoveanyJBundle.message("dialog.xpath.expr.add.title"),
            Messages.getQuestionIcon()
        ) ?: return
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        val exprs = workingXmlGroups[groupIndex].xpathExpressions
        if (trimmed !in exprs) {
            exprs += trimmed
            xmlXpathExprModel.setItems(exprs)
        }
        val idx = exprs.indexOf(trimmed)
        if (idx >= 0) {
            xmlXpathExprTable.setRowSelectionInterval(idx, idx)
        }
    }

    private fun editXpathExpression() {
        val groupIndex = xmlPathTable.selectedRow
        if (groupIndex !in workingXmlGroups.indices) return
        val exprs = workingXmlGroups[groupIndex].xpathExpressions
        val exprRow = xmlXpathExprTable.selectedRow
        if (exprRow !in exprs.indices) return

        val current = exprs[exprRow]
        val input = Messages.showInputDialog(
            project,
            LoveanyJBundle.message("dialog.xpath.expr.edit.message"),
            LoveanyJBundle.message("dialog.xpath.expr.edit.title"),
            Messages.getQuestionIcon(),
            current,
            null
        ) ?: return
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        exprs[exprRow] = trimmed
        xmlXpathExprModel.setItems(exprs)
        xmlXpathExprTable.setRowSelectionInterval(exprRow, exprRow)
    }

    private fun removeXpathExpression() {
        val groupIndex = xmlPathTable.selectedRow
        if (groupIndex !in workingXmlGroups.indices) return
        val exprs = workingXmlGroups[groupIndex].xpathExpressions
        val exprRow = xmlXpathExprTable.selectedRow
        if (exprRow !in exprs.indices) return

        exprs.removeAt(exprRow)
        xmlXpathExprModel.setItems(exprs)
        if (exprs.isNotEmpty()) {
            val nextRow = exprRow.coerceAtMost(exprs.lastIndex)
            xmlXpathExprTable.setRowSelectionInterval(nextRow, nextRow)
        }
    }

    private fun normalizedWorkingXmlGroups(): List<XmlPathXpathGroup> {
        return workingXmlGroups.mapNotNull { group ->
            val regex = group.pathRegex.trim()
            val exprs = group.xpathExpressions
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toMutableList()
            if (regex.isEmpty() && exprs.isEmpty()) null
            else XmlPathXpathGroup(pathRegex = regex, xpathExpressions = exprs)
        }
    }

    private fun validateXmlGroups(groups: List<XmlPathXpathGroup>) {
        val factory = XPathFactory.newInstance()
        for (group in groups) {
            if (group.pathRegex.isNotEmpty()) {
                try {
                    Regex(group.pathRegex)
                } catch (e: PatternSyntaxException) {
                    throw ConfigurationException(
                        LoveanyJBundle.message("error.invalid.xml.path.regex", group.pathRegex, e.message ?: "")
                    )
                }
            }
            for (xpath in group.xpathExpressions) {
                try {
                    factory.newXPath().compile(xpath)
                } catch (e: Exception) {
                    throw ConfigurationException(
                        LoveanyJBundle.message("error.invalid.xpath.expr", xpath, e.message ?: "")
                    )
                }
            }
        }
    }

    private fun validateRegexes(patterns: List<String>, label: String) {
        for (pattern in patterns) {
            try {
                Regex(pattern)
            } catch (e: PatternSyntaxException) {
                throw ConfigurationException(
                    LoveanyJBundle.message("error.invalid.regex.with.label", label, pattern, e.message ?: "")
                )
            }
        }
    }

    private fun createSimpleTablePanel(
        table: JBTable,
        model: SingleColumnTableModel,
        addTitle: String,
        addHint: String,
        editTitle: String
    ): JPanel = ToolbarDecorator.createDecorator(table)
        .setAddAction { addSimpleItem(model, table, addTitle, addHint) }
        .setEditAction { editSimpleItem(model, table, editTitle) }
        .setRemoveAction { removeSimpleSelectedRow(model, table) }
        .disableUpDownActions()
        .createPanel()

    private fun createConfiguredTable(model: SingleColumnTableModel): JBTable =
        JBTable(model).apply {
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
            tableHeader.reorderingAllowed = false
        }

    private fun addSimpleItem(model: SingleColumnTableModel, table: JBTable, title: String, message: String) {
        val input = Messages.showInputDialog(project, message, title, Messages.getQuestionIcon()) ?: return
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        model.addRow(arrayOf<Any>(trimmed))
        val newRow = model.rowCount - 1
        table.setRowSelectionInterval(newRow, newRow)
    }

    private fun editSimpleItem(model: SingleColumnTableModel, table: JBTable, title: String) {
        val row = table.selectedRow
        if (row < 0) return
        val current = model.getValueAt(row, 0)?.toString().orEmpty()
        val input = Messages.showInputDialog(
            project,
            LoveanyJBundle.message("dialog.common.edit.message"),
            title,
            Messages.getQuestionIcon(),
            current,
            null
        ) ?: return
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        model.setValueAt(trimmed, row, 0)
    }

    private fun removeSimpleSelectedRow(model: SingleColumnTableModel, table: JBTable) {
        val row = table.selectedRow
        if (row < 0) return
        model.removeRow(row)
        if (model.rowCount > 0) {
            val nextRow = row.coerceAtMost(model.rowCount - 1)
            table.setRowSelectionInterval(nextRow, nextRow)
        }
    }

    private fun currentItems(model: SingleColumnTableModel): List<String> =
        (0 until model.rowCount)
            .mapNotNull { row -> model.getValueAt(row, 0)?.toString()?.trim() }
            .filter { it.isNotEmpty() }

    private class SingleColumnTableModel(columnName: String) :
        DefaultTableModel(arrayOf<Any>(columnName), 0) {
        fun setItems(items: List<String>) {
            rowCount = 0
            for (item in items) {
                addRow(arrayOf<Any>(item))
            }
        }

        override fun isCellEditable(row: Int, column: Int): Boolean = false
    }
}