// Overview screen listing tasks from all notes, with completed tasks shown or hidden.
package com.emberr.presentation.home.overview.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CredentialsEdit
import com.emberr.presentation.calendar.itemeditor.ItemEditorSheetHost
import com.emberr.presentation.shared.components.visuals.EmptyStateTextColor
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel
import com.emberr.data.local.room.entity.ACCOUNT_TASKS_INBOX_NOTE_ID
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.model.idsWithSubtasksInside
import com.emberr.domain.util.eventbus.WidgetComposeRequest
import com.emberr.domain.util.eventbus.WidgetComposeRequestBus
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.editor.markdown.copyEmberrBlocks
import com.emberr.presentation.shared.editor.selection.BlockSelectionMenuContent
import com.emberr.presentation.shared.editor.selection.BlockSelectionPill
import com.emberr.presentation.shared.editor.selection.TextCaret
import com.emberr.presentation.shared.editor.EditorScreen
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.EditorActions
import com.emberr.presentation.shared.editor.FocusRequest
import com.emberr.presentation.shared.editor.blockViews.checkbox.PriorityMarks
import com.emberr.presentation.shared.editor.blockViews.checkbox.subtaskProgressByTaskId
import dev.chrisbanes.haze.HazeState
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.home.overview.OverviewContentTopPadding
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.layout.titleUnlessShownInTab
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check_square
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.list_sort_descending
import emberr.shared.generated.resources.editor_high_priority
import emberr.shared.generated.resources.editor_low_priority
import emberr.shared.generated.resources.editor_medium_priority
import emberr.shared.generated.resources.overview_tasks_group_by
import emberr.shared.generated.resources.overview_tasks_no_date
import emberr.shared.generated.resources.overview_tasks_no_priority
import emberr.shared.generated.resources.overview_tasks_overdue
import emberr.shared.generated.resources.overview_tasks_upcoming
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.overview_section_tasks
import emberr.shared.generated.resources.overview_tasks_add_task
import emberr.shared.generated.resources.overview_tasks_add_task_description
import emberr.shared.generated.resources.overview_tasks_all_caught_up
import emberr.shared.generated.resources.overview_tasks_completed
import emberr.shared.generated.resources.overview_tasks_completed_tasks
import emberr.shared.generated.resources.overview_tasks_hide_completed
import emberr.shared.generated.resources.overview_tasks_none_completed
import emberr.shared.generated.resources.overview_tasks_note
import emberr.shared.generated.resources.overview_tasks_repeating
import emberr.shared.generated.resources.overview_tasks_show_completed
import emberr.shared.generated.resources.overview_tasks_today
import emberr.shared.generated.resources.overview_tasks_tomorrow
import emberr.shared.generated.resources.overview_tasks_yesterday
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.util.time.RelativeDayLabels
import com.emberr.domain.util.time.relativeDayLabel

private val TitleInsetWithOneButton = 112.dp
private val TitleInsetWithTwoButtons = 168.dp

/** The Tasks screen: every to-do from all notes, grouped by note, priority or due date, with completed ones on a second view. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    onNavigateBack: () -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onNavigateToEditor: (String) -> Unit = {},
    viewModel: TasksViewModel = koinViewModel(),
) {
    val isLoading: Boolean by viewModel.isLoading.collectAsState()
    val blocks: List<NoteBlock> by viewModel.visibleBlocks.collectAsState()
    val isShowingCompleted: Boolean by viewModel.isShowingCompleted.collectAsState()
    val grouping: TasksGrouping by viewModel.grouping.collectAsState()
    val shownGrouping = if (isShowingCompleted) TasksGrouping.NOTE else grouping
    var showsGroupingMenu by remember { mutableStateOf(false) }
    var taskOptionsTargetBlockId by remember { mutableStateOf<String?>(null) }
    var taskOptionsOccurrenceDate by remember { mutableStateOf<String?>(null) }

    val selectedBlockIds: Set<String> by viewModel.selectedBlockIds.collectAsState()
    val isSelectionMode = selectedBlockIds.isNotEmpty()
    val clipboardManager = LocalClipboardManager.current
    val focusRequest: FocusRequest? by viewModel.focusRequest.collectAsState()
    val allLinkableNotes by viewModel.allLinkableNotes.collectAsState(emptyList())
    val notesInEverySpace by viewModel.notesInEverySpace.collectAsState()
    val blockLocations by viewModel.blockLocations.collectAsState()
    val repeatDaysByBlockId by viewModel.visibleRepeatDaysByBlockId.collectAsState()
    val taskNesting by viewModel.taskNesting.collectAsState()
    val topTaskById = remember(blocks, taskNesting) { topTaskByTaskId(blocks, taskNesting.parentIdsBySubtaskId) }
    val topTasks = remember(blocks, topTaskById) { blocks.filter { block -> topTaskById[block.id]?.id == block.id } }
    val subtaskProgressById = remember(blocks, taskNesting) { subtaskProgressByTaskId(blocks, taskNesting.parentIdsBySubtaskId) }

    val noteTitleById by viewModel.noteTitlesById.collectAsState()
    val noteHeadingById by viewModel.noteHeadingsById.collectAsState()
    val inboxNoteIds = remember(noteTitleById) {
        noteTitleById.filterValues { it.equals("Inbox", ignoreCase = true) }.keys + ACCOUNT_TASKS_INBOX_NOTE_ID
    }
    val repeatingLabel = stringResource(Res.string.overview_tasks_repeating)
    val noteLabel = stringResource(Res.string.overview_tasks_note)
    val relativeDayLabels = RelativeDayLabels(
        today = stringResource(Res.string.overview_tasks_today),
        tomorrow = stringResource(Res.string.overview_tasks_tomorrow),
        yesterday = stringResource(Res.string.overview_tasks_yesterday)
    )
    val priorityLabels = mapOf(
        TaskPriority.HIGH to stringResource(Res.string.editor_high_priority),
        TaskPriority.MEDIUM to stringResource(Res.string.editor_medium_priority),
        TaskPriority.LOW to stringResource(Res.string.editor_low_priority),
        TaskPriority.NONE to stringResource(Res.string.overview_tasks_no_priority)
    )
    val dueGroupLabels = mapOf(
        TaskDueGroup.OVERDUE to stringResource(Res.string.overview_tasks_overdue),
        TaskDueGroup.TODAY to relativeDayLabels.today,
        TaskDueGroup.TOMORROW to relativeDayLabels.tomorrow,
        TaskDueGroup.UPCOMING to stringResource(Res.string.overview_tasks_upcoming),
        TaskDueGroup.NO_DATE to stringResource(Res.string.overview_tasks_no_date)
    )
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val sectionLabelFor = remember(
        blockLocations, inboxNoteIds, noteHeadingById, repeatDaysByBlockId, repeatingLabel, noteLabel, relativeDayLabels,
        shownGrouping, priorityLabels, dueGroupLabels, today, topTaskById
    ) {
        { shownBlock: NoteBlock ->
            val block = topTaskById[shownBlock.id] ?: shownBlock
            val location = blockLocations[block.id]
            when {
                shownGrouping == TasksGrouping.PRIORITY -> priorityLabels[block.taskPriority()]
                shownGrouping == TasksGrouping.DUE_DATE ->
                    dueGroupLabels[dueGroupOf(taskDay(block, location, repeatDaysByBlockId[block.id]), today)]
                block.id in repeatDaysByBlockId -> repeatingLabel
                location == null -> null
                !location.isDaily && location.noteId in inboxNoteIds -> null
                location.isDaily -> relativeDayLabel(location.noteId, relativeDayLabels)
                else -> noteHeadingById[location.noteId] ?: noteLabel
            }
        }
    }
    val headingsShowPriority = shownGrouping == TasksGrouping.PRIORITY
    val priorityHeadingMarks: @Composable (NoteBlock) -> Unit = { block -> PriorityMarks(block.taskPriority()) }
    val trailingLabelFor = remember(repeatDaysByBlockId, relativeDayLabels) {
        { block: NoteBlock ->
            val repeatDay = repeatDaysByBlockId[block.id]
            if (repeatDay == null) null else relativeDayLabel(repeatDay, relativeDayLabels)
        }
    }
    val blocksInNoteOrder = remember(topTasks, blockLocations, inboxNoteIds, noteHeadingById, repeatDaysByBlockId) {
        val (repeatingBlocks, nonRepeatingBlocks) = topTasks.partition { block -> block.id in repeatDaysByBlockId }
        val sortedRepeatingBlocks = repeatingBlocks.sortedWith(
            compareBy(
                { block -> repeatDaysByBlockId[block.id] },
                { block -> (block as? CheckboxBlock)?.reminderTimestamp ?: Long.MAX_VALUE }
            )
        )
        val (rest, located) = nonRepeatingBlocks.partition { block ->
            val location = blockLocations[block.id]
            location == null || (!location.isDaily && location.noteId in inboxNoteIds)
        }
        val dailyBlocks = located
            .filter { blockLocations[it.id]?.isDaily == true }
            .sortedBy { blockLocations[it.id]?.noteId }
        val noteBlocks = located
            .filter { blockLocations[it.id]?.isDaily == false }
            .sortedWith(
                compareBy(
                    { noteHeadingById[blockLocations[it.id]?.noteId] ?: "" },
                    { blockLocations[it.id]?.noteId ?: "" }
                )
            )
        rest + sortedRepeatingBlocks + dailyBlocks + noteBlocks
    }
    val groupedBlocks = remember(blocksInNoteOrder, blocks, taskNesting, blockLocations, repeatDaysByBlockId, shownGrouping, today) {
        val dayOf = { block: NoteBlock -> taskDay(block, blockLocations[block.id], repeatDaysByBlockId[block.id]) }
        val topTasksInOrder = when (shownGrouping) {
            TasksGrouping.NOTE -> blocksInNoteOrder
            TasksGrouping.PRIORITY -> blocksInNoteOrder.sortedByPriority(dayOf)
            TasksGrouping.DUE_DATE -> blocksInNoteOrder.sortedByDueDate(today, dayOf)
        }
        arrangedInFamilies(topTasksInOrder, blocks, taskNesting)
    }
    val selectedIdsWithSubtasks = remember(selectedBlockIds, taskNesting) {
        taskNesting.parentIdsBySubtaskId.idsWithSubtasksInside(selectedBlockIds)
    }

    KmpBackHandler(enabled = isSelectionMode) {
        viewModel.clearSelection()
    }

    KmpBackHandler(enabled = isShowingCompleted) {
        viewModel.toggleCompletedView()
    }

    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    /** Copies the selected to-dos with every line inside them from their notes; returns false when the notes can't be read. */
    suspend fun copySelectionWithEverythingInside(): Boolean {
        val blocksToCopy = viewModel.selectedBlocksWithEverythingInside()
        if (blocksToCopy.isEmpty()) return false
        clipboardManager.copyEmberrBlocks(blocksToCopy, allLinkableNotes)
        return true
    }
    val copySelectedBlocks: () -> Unit = {
        // Copies the selected to-dos and clears the selection; the selection stays when nothing could be copied.
        scope.launch {
            if (copySelectionWithEverythingInside()) viewModel.clearSelection()
        }
    }
    val cutSelectedBlocks: () -> Unit = {
        // Copies the selected to-dos, then deletes them; nothing is deleted when nothing could be copied.
        scope.launch {
            if (copySelectionWithEverythingInside()) viewModel.deleteSelectedBlocks()
        }
    }
    val density = LocalDensity.current

    var titleTopPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var topBarBottomPx by remember { mutableFloatStateOf(0f) }
    var baselineDistancePx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val collapseRangePx = with(density) { 32.dp.toPx() }
    val isAtScrollTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }
    LaunchedEffect(isAtScrollTop, titleTopPx, topBarBottomPx) {
        if (isAtScrollTop) baselineDistancePx = titleTopPx - topBarBottomPx
    }
    val titleCollapseProgress by remember {
        derivedStateOf {
            val distance = titleTopPx - topBarBottomPx
            val scrolledPx = (baselineDistancePx - distance).coerceAtLeast(0f)
            (scrolledPx / collapseRangePx).coerceIn(0f, 1f)
        }
    }
    val onCollapsedTitleClick: () -> Unit = {
        // Scrolls back to the top of the list.
        scope.launch { listState.animateScrollToItem(0) }
    }

    // Reads the tasks, and adds one when the widget asked for it.
    LaunchedEffect(Unit) {
        viewModel.loadAllTasks()
        if (WidgetComposeRequestBus.consume(WidgetComposeRequest.NEW_TASK)) {
            viewModel.insertNewReminder()
        }
    }

    val topPadding = OverviewContentTopPadding
    val bottomPadding = 120.dp

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
        ) {

            if (isLoading || blocks.isEmpty()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = hazeState)
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding)
                ) {
                    item {
                        ScreenTitle(
                            isShowingCompleted,
                            modifier = Modifier.onGloballyPositioned { titleTopPx = it.positionInRoot().y }
                        )
                    }
                    item {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            } else {
                                Text(
                                    text = if (isShowingCompleted) stringResource(Res.string.overview_tasks_none_completed) else stringResource(Res.string.overview_tasks_all_caught_up),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = EmptyStateTextColor
                                )
                            }
                        }
                    }
                }

                EmberrVerticalScrollbar(
                    listState = listState,
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(top = 80.dp, bottom = 24.dp)
                )
            } else {
                val editorActions = remember(viewModel, onOpenFile, headingsShowPriority) {
                    object : EditorActions {
                        override fun onClearSlashQuery() {}
                        override fun onReplaceSlashQuery(replacement: String) {}
                        override fun onClearFocusRequest() = viewModel.clearFocusRequest()
                        override fun onUpdateText(id: String, text: String) = viewModel.updateBlockText(id, text)
                        override fun onToggleCheckbox(id: String, checked: Boolean) = viewModel.toggleCheckbox(id, checked)
                        override fun countOpenSubtasks(id: String): Int = viewModel.countOpenSubtasks(id)
                        override fun onCheckTaskWithSubtasks(id: String) = viewModel.checkTaskWithSubtasks(id)
                        override fun onFocusBlock(id: String) = viewModel.setFocusedBlock(id)
                        override fun onEnterPressed(id: String, before: String, after: String) = viewModel.handleEnter(id, before, after)
                        override fun onBackspaceOnEmpty(id: String): TextCaret? {
                            viewModel.handleBackspaceOnEmpty(id)
                            return null
                        }
                        override fun onToggleSelection(id: String) = viewModel.toggleSelection(id)
                        override fun onUpdateReminder(id: String, timestamp: Long?, allDay: AllDaySpan?) = viewModel.updateReminder(id, timestamp, allDay)
                        override val canSetRepeat: Boolean get() = true
                        override fun onUpdateRepeat(id: String, rule: RecurrenceRule?) = viewModel.updateRepeat(id, rule)
                        override val canSetPriority: Boolean get() = true
                        override fun onUpdatePriority(id: String, priority: TaskPriority) = viewModel.updatePriority(id, priority)
                        override val canChangeTaskStatus: Boolean get() = true
                        override fun onUpdateInProgress(id: String, isInProgress: Boolean) = viewModel.updateInProgress(id, isInProgress)
                        override val showsPriorityMarks: Boolean get() = !headingsShowPriority
                        override fun onOpenTaskOptions(blockId: String, occurrenceDate: String?) {
                            taskOptionsTargetBlockId = blockId
                            taskOptionsOccurrenceDate = occurrenceDate
                        }
                        override fun onOpenFile(filePath: String, mimeType: String) { onOpenFile(filePath, mimeType) }
                        override fun onChangeBlockType(type: String) {}
                        override fun onToggleFormat(format: String) {}
                        override fun onAdjustIndentation(increase: Boolean) {}
                        override fun onSetBlockAlignment(alignment: TextAlignment) {}
                        override fun onToggleExpand(id: String) {}
                        override fun onUrlSubmit(id: String, url: String) {}
                        override fun onImagePicked(id: String, uri: String) {}
                        override fun onDocumentPicked(id: String, uri: String) {}
                        override fun onAddBlankBlock() {}
                        override fun onInsertMediaBlock(type: String) {}
                        override fun onOutsideTap() {}
                        override fun onVoiceRecorded(id: String, filePath: String, duration: Int) {}
                        override fun onRemoveVoice(id: String) {}
                        override fun onStartRecording() {}
                        override fun onStopRecording(blockId: String, cancel: Boolean) {}
                        override fun onPlayAudio(filePath: String, onComplete: () -> Unit) {}
                        override fun onStopAudio() {}
                        override fun onDeleteBlock(id: String) {}
                        override fun onRequestImagePicker(blockId: String) {}
                        override fun onRequestDocumentPicker(blockId: String) {}
                        override fun onTogglePin() {}
                        override fun onUpdateTable(id: String, rows: List<List<String>>) {}
                        override fun onChangeTableShape(id: String, rows: List<List<String>>, rowIds: List<String>, columnIds: List<String>) {}
                        override fun onUpdateCredentials(id: String, edit: CredentialsEdit) {}
                        override fun onUpdateTableStyle(
                            id: String,
                            cellStyles: Map<String, com.emberr.domain.model.TableCellStyle>,
                            rowStyles: Map<String, com.emberr.domain.model.TableCellStyle>,
                            columnStyles: Map<String, com.emberr.domain.model.TableCellStyle>
                        ) {}
                        override fun onAddBlockAbove(id: String) {}
                        override fun onAddBlockBelow(id: String) {}
                        override fun onRequestCamera(blockId: String) {}
                        override fun onNoteLinkClick(noteId: String) {
                            onNavigateToEditor(noteId)
                        }
                        override fun onCreateLinkedNote(title: String): String {
                            return viewModel.createLinkedNote(title)
                        }
                        override suspend fun getNoteMetadata(noteId: String) = viewModel.getNoteMetadata(noteId)
                        override fun onUpdateLinkedNoteOptions(id: String, showIcon: Boolean, showCoverImage: Boolean) {}
                        override fun onUpdateCalloutStyle(id: String, calloutType: CalloutType, isFoldable: Boolean) {}
                        override fun onUpdateCodeBlockOptions(id: String, language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) {}
                        override fun onUpdatePropertyText(id: String, text: String) {}
                        override fun onUpdatePropertyDate(id: String, range: PropertyDateRange) {}
                        override fun onUpdatePropertyTags(id: String, tags: List<String>) {}
                        override fun onUpdatePropertyChecked(id: String, isChecked: Boolean) {}
                        override val databaseBlockEditor: DatabaseBlockEditor? = null
                    }
                }

                EditorScreen(
                    blocks = groupedBlocks,
                    actions = editorActions,
                    focusRequest = focusRequest,
                    selectedBlockIds = selectedBlockIds,
                    highlightedBlockIds = selectedIdsWithSubtasks,
                    onClearSelection = { viewModel.clearSelection() },
                    onDeleteSelectedBlocks = { viewModel.deleteSelectedBlocks() },
                    selectionMenuContent = { closeMenu ->
                        BlockSelectionMenuContent(
                            selectedCount = selectedBlockIds.size,
                            onCloseMenu = closeMenu,
                            onCopy = copySelectedBlocks,
                            onCut = cutSelectedBlocks,
                            onDelete = { viewModel.deleteSelectedBlocks() },
                            onSelectAll = { viewModel.selectAllBlocks() },
                            onClearSelection = { viewModel.clearSelection() }
                        )
                    },
                    topContentPadding = topPadding,
                    allLinkableNotes = allLinkableNotes,
                    notesInEverySpace = notesInEverySpace,
                    sectionLabelFor = sectionLabelFor,
                    sectionLeadingContent = if (headingsShowPriority) priorityHeadingMarks else null,
                    trailingLabelFor = trailingLabelFor,
                    subtaskProgressById = subtaskProgressById,
                    headerContent = {
                        ScreenTitle(
                            isShowingCompleted,
                            modifier = Modifier.onGloballyPositioned { titleTopPx = it.positionInRoot().y }
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = hazeState)
                        .background(MaterialTheme.colorScheme.background),
                    listState = listState
                )
            }


            EmberrTopHeaderBar(
                modifier = Modifier.align(Alignment.TopCenter),
                topEdgeFadeAlpha = if (isAtScrollTop) 0f else 1f,
                title = if (isShowingCompleted) {
                    stringResource(Res.string.overview_tasks_completed)
                } else {
                    titleUnlessShownInTab(stringResource(Res.string.overview_section_tasks))
                },
                titleVisibility = titleCollapseProgress,
                titleSideInset = if (isShowingCompleted) TitleInsetWithOneButton else TitleInsetWithTwoButtons,
                onTitleClick = onCollapsedTitleClick,
                hazeState = hazeState,
                contentPadding = topHeaderBarPadding(top = PageHeaderTopPadding),
                showBackButton = pageHasBackButton() || isShowingCompleted,
                backTooltip = stringResource(Res.string.common_back),
                onPositioned = { topBarBottomPx = it.positionInRoot().y + it.size.height },
                onBackClick = {
                    if (isSelectionMode) viewModel.clearSelection()
                    else if (isShowingCompleted) viewModel.toggleCompletedView()
                    else onNavigateBack()
                },
                actions = {
                    if (!isSelectionMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!isShowingCompleted) {
                                val groupingMenuAnchor = rememberMobileMenuAnchor()
                                Box(modifier = Modifier.mobileMenuArea(groupingMenuAnchor).mobileMenuTrigger(groupingMenuAnchor)) {
                                    TopBarIconButton(
                                        icon = painterResource(Res.drawable.list_sort_descending),
                                        contentDescription = stringResource(Res.string.overview_tasks_group_by),
                                        bgColor = Color.Transparent,
                                        tint = if (grouping == TasksGrouping.NOTE) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                                        hazeState = hazeState,
                                        hazeStyle = EmberrBlur.Regular,
                                        tooltip = stringResource(Res.string.overview_tasks_group_by),
                                        onClick = { showsGroupingMenu = true }
                                    )
                                    TasksGroupingMenu(
                                        anchor = groupingMenuAnchor,
                                        expanded = showsGroupingMenu,
                                        chosenGrouping = grouping,
                                        onDismiss = { showsGroupingMenu = false },
                                        onChoose = { chosen -> viewModel.chooseGrouping(chosen) }
                                    )
                                }
                            }

                            TopBarIconButton(
                                icon = painterResource(Res.drawable.check_square),
                                contentDescription = stringResource(Res.string.overview_tasks_completed_tasks),
                                bgColor = Color.Transparent,
                                tint = if (isShowingCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                hazeState = hazeState,
                                hazeStyle = EmberrBlur.Regular,
                                tooltip = if (isShowingCompleted) stringResource(Res.string.overview_tasks_hide_completed) else stringResource(Res.string.overview_tasks_show_completed),
                                onClick = { viewModel.toggleCompletedView() }
                            )

                            TopBarIconButton(
                                icon = painterResource(Res.drawable.plus),
                                contentDescription = stringResource(Res.string.overview_tasks_add_task_description),
                                bgColor = Color.Transparent,
                                tint = MaterialTheme.colorScheme.primary,
                                hazeState = hazeState,
                                hazeStyle = EmberrBlur.Regular,
                                tooltip = stringResource(Res.string.overview_tasks_add_task),
                                onClick = { viewModel.insertNewReminder() }
                            )
                        }
                    }
                }
            )

            BlockSelectionPill(
                isVisible = isSelectionMode && !isDesktopPlatform,
                selectedCount = selectedBlockIds.size,
                onClearSelection = { viewModel.clearSelection() },
                onSelectAll = { viewModel.selectAllBlocks() },
                hazeState = hazeState,
                onCopy = copySelectedBlocks,
                onCut = cutSelectedBlocks,
                onAddBlockAbove = {},
                onAddBlockBelow = {},
                onTogglePin = {},
                onDelete = { viewModel.deleteSelectedBlocks() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (isDesktopPlatform) Modifier.padding(bottom = 16.dp) else Modifier.navigationBarsPadding())
            )

            ItemEditorSheetHost(
                targetItemId = taskOptionsTargetBlockId,
                targetOccurrenceDate = taskOptionsOccurrenceDate,
                onDismissTarget = {
                    taskOptionsTargetBlockId = null
                    taskOptionsOccurrenceDate = null
                }
            )
        }
    }
}

/** The large Tasks or Completed title at the top of the list. */
@Composable
private fun ScreenTitle(isShowingCompleted: Boolean, modifier: Modifier = Modifier) {
    val titleStyle = MaterialTheme.typography.titleLarge.let {
        it.copy(fontSize = it.fontSize * 1.5f, lineHeight = it.lineHeight * 1.2f)
    }
    Text(
        text = if (isShowingCompleted) stringResource(Res.string.overview_tasks_completed) else stringResource(Res.string.overview_section_tasks),
        style = titleStyle,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .padding(horizontal = if (isDesktopPlatform) 40.dp else 19.dp)
            .padding(bottom = 8.dp)
    )
}
