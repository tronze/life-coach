package com.iljo.lifecoach.healthconnect.ui

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iljo.lifecoach.healthconnect.nativeapp.ChatMessage
import com.iljo.lifecoach.healthconnect.nativeapp.AiSuggestion
import com.iljo.lifecoach.healthconnect.nativeapp.LocalLifeCoachStore
import com.iljo.lifecoach.healthconnect.nativeapp.OpenAiCoachClient
import com.iljo.lifecoach.healthconnect.nativeapp.ScheduleItem
import com.iljo.lifecoach.healthconnect.nativeapp.StressAnalysis
import com.iljo.lifecoach.healthconnect.nativeapp.StressHealthRepository
import com.iljo.lifecoach.healthconnect.nativeapp.StressSignals
import com.iljo.lifecoach.healthconnect.nativeapp.TodoStatus
import com.iljo.lifecoach.healthconnect.nativeapp.analyzeStress
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("홈", Icons.Outlined.Home),
    Schedule("일정", Icons.Outlined.CalendarMonth),
    Health("스트레스", Icons.Outlined.Favorite),
    Chat("코치", Icons.AutoMirrored.Outlined.Chat)
}

private sealed interface ScheduleRoute {
    data object Calendar : ScheduleRoute
    data object Add : ScheduleRoute
    data class Detail(val id: Long) : ScheduleRoute
    data class Edit(val id: Long) : ScheduleRoute
}

class LifeCoachViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalLifeCoachStore(application)
    private val healthRepository = StressHealthRepository(application)
    private val openAi = OpenAiCoachClient()

    val schedules: StateFlow<List<ScheduleItem>> = store.schedules
    val messages: StateFlow<List<ChatMessage>> = store.messages
    val userInsight = store.userInsight
    var stressSignals by mutableStateOf(StressSignals())
        private set
    var stressLoading by mutableStateOf(false)
        private set
    var chatLoading by mutableStateOf(false)
        private set
    var managementLoading by mutableStateOf(false)
        private set
    var managementSuggestions by mutableStateOf<List<AiSuggestion>>(emptyList())
        private set
    var scheduleSuggestionLoading by mutableStateOf(false)
        private set
    var scheduleSuggestionItemId by mutableStateOf<Long?>(null)
        private set
    var scheduleSuggestions by mutableStateOf<List<AiSuggestion>>(emptyList())
        private set
    var healthMessage by mutableStateOf("")
        private set

    val healthPermissions: Set<String> = healthRepository.permissions

    suspend fun refreshStress() {
        stressLoading = true
        healthMessage = ""
        stressSignals = runCatching { healthRepository.readSignals() }
            .getOrElse {
                healthMessage = it.localizedMessage ?: "Health Connect 데이터를 읽지 못했어요."
                StressSignals(missingPermissions = healthPermissions.toList())
            }
        if (stressSignals.missingPermissions.isNotEmpty()) {
            healthMessage = "심박 및 수면 관련 권한이 필요해요."
        }
        stressLoading = false
    }

    suspend fun refreshStressAndManagement() {
        refreshStress()
        refreshManagementSuggestions()
    }

    suspend fun refreshManagementSuggestions() {
        managementLoading = true
        val today = LocalDate.now()
        val scheduleWindow = schedules.value.filter { item ->
            !item.endDate.isBefore(today.minusDays(14)) && !item.startDate.isAfter(today.plusDays(14))
        }
        val healthWindow = runCatching { healthRepository.readDailyHealthWindow(14) }.getOrDefault(emptyList())
        managementSuggestions = openAi.managementSuggestions(scheduleWindow, healthWindow, analyzeStress(stressSignals), userInsight.value)
        managementLoading = false
    }

    suspend fun refreshScheduleSuggestions(item: ScheduleItem) {
        scheduleSuggestionItemId = item.id
        scheduleSuggestionLoading = true
        scheduleSuggestions = emptyList()
        val nearbySchedules = schedules.value.filter { other ->
            other.id != item.id &&
                !other.endDate.isBefore(item.startDate.minusDays(14)) &&
                !other.startDate.isAfter(item.endDate.plusDays(14))
        }
        scheduleSuggestions = openAi.scheduleActionSuggestions(item, nearbySchedules, analyzeStress(stressSignals), userInsight.value)
        scheduleSuggestionLoading = false
    }

    fun addSchedule(
        title: String,
        startDate: LocalDate,
        endDate: LocalDate,
        startTime: LocalTime?,
        endTime: LocalTime?,
        isTodo: Boolean,
        memo: String
    ) {
        store.addSchedule(title, startDate, endDate, startTime, endTime, isTodo, memo)
    }

    fun updateSchedule(item: ScheduleItem) = store.updateSchedule(item)

    fun updateTodoStatus(id: Long, status: TodoStatus) {
        store.updateTodoStatus(id, status)
    }

    suspend fun sendChat(text: String) {
        if (text.isBlank()) return
        store.addMessage("user", text)
        chatLoading = true
        val reply = openAi.send(text, schedules.value, analyzeStress(stressSignals), userInsight.value)
        store.addMessage("assistant", reply)
        val updatedInsight = openAi.updateUserInsight(messages.value, userInsight.value)
        store.updateUserInsight(updatedInsight)
        chatLoading = false
    }

    suspend fun startChatWithContext(text: String) {
        sendChat(text)
    }
}

@Composable
fun LifeCoachNativeApp(viewModel: LifeCoachViewModel = viewModel()) {
    var selectedTab by remember { mutableStateOf(Tab.Home) }
    val schedules by viewModel.schedules.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        scope.launch { viewModel.refreshStressAndManagement() }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStressAndManagement()
    }

    val openCoachWithPrompt: (String) -> Unit = { prompt ->
        selectedTab = Tab.Chat
        scope.launch { viewModel.startChatWithContext(prompt) }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            Tab.Home -> HomeScreen(
                schedules = schedules,
                analysis = analyzeStress(viewModel.stressSignals),
                onAskCoach = { selectedTab = Tab.Chat },
                onStatus = viewModel::updateTodoStatus,
                modifier = Modifier.padding(padding)
            )
            Tab.Schedule -> ScheduleHost(
                schedules = schedules,
                onAdd = viewModel::addSchedule,
                onUpdate = viewModel::updateSchedule,
                onStatus = viewModel::updateTodoStatus,
                scheduleSuggestions = viewModel.scheduleSuggestions,
                suggestionLoading = viewModel.scheduleSuggestionLoading,
                suggestionItemId = viewModel.scheduleSuggestionItemId,
                onLoadSuggestions = { item -> scope.launch { viewModel.refreshScheduleSuggestions(item) } },
                onOpenSuggestion = { suggestion -> openCoachWithPrompt(suggestion.prompt) },
                modifier = Modifier.padding(padding)
            )
            Tab.Health -> StressScreen(
                signals = viewModel.stressSignals,
                analysis = analyzeStress(viewModel.stressSignals),
                loading = viewModel.stressLoading,
                managementSuggestions = viewModel.managementSuggestions,
                managementLoading = viewModel.managementLoading,
                message = viewModel.healthMessage,
                onRequestPermissions = { permissionLauncher.launch(viewModel.healthPermissions) },
                onRefresh = { scope.launch { viewModel.refreshStressAndManagement() } },
                onRefreshManagement = { scope.launch { viewModel.refreshManagementSuggestions() } },
                onOpenSuggestion = { suggestion -> openCoachWithPrompt(suggestion.prompt) },
                modifier = Modifier.padding(padding)
            )
            Tab.Chat -> ChatScreen(
                messages = messages,
                loading = viewModel.chatLoading,
                onSend = { text -> scope.launch { viewModel.sendChat(text) } },
                modifier = Modifier.padding(padding)
            )
        }
    }
}

@Composable
private fun Screen(title: String, subtitle: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { content() }
    }
}

@Composable
private fun HomeScreen(
    schedules: List<ScheduleItem>,
    analysis: StressAnalysis,
    onAskCoach: () -> Unit,
    onStatus: (Long, TodoStatus) -> Unit,
    modifier: Modifier
) {
    val today = schedules.filter { it.isOnDate(LocalDate.now()) }
    Screen("LifeCoach", "오늘 할 일과 회복 리듬을 단순하게 정리해요.", modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Button(onClick = onAskCoach, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null)
                Text("LifeCoach에게 물어보기", modifier = Modifier.padding(start = 8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("오늘 할 일", "${today.count { it.isTodo }}개", "로컬에 저장됨", Modifier.weight(1f))
                SummaryCard("스트레스", if (analysis.score == 0) "-" else "${analysis.score}/100", analysis.label, Modifier.weight(1f))
            }
            Text("오늘 목록", fontWeight = FontWeight.Bold)
            if (today.isEmpty()) Text("아직 오늘 일정이 없어요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            today.forEach { item ->
                SwipeScheduleRow(item = item, onClick = {}, onStatus = onStatus)
            }
        }
    }
}

@Composable
private fun ScheduleHost(
    schedules: List<ScheduleItem>,
    onAdd: (String, LocalDate, LocalDate, LocalTime?, LocalTime?, Boolean, String) -> Unit,
    onUpdate: (ScheduleItem) -> Unit,
    onStatus: (Long, TodoStatus) -> Unit,
    scheduleSuggestions: List<AiSuggestion>,
    suggestionLoading: Boolean,
    suggestionItemId: Long?,
    onLoadSuggestions: (ScheduleItem) -> Unit,
    onOpenSuggestion: (AiSuggestion) -> Unit,
    modifier: Modifier
) {
    var route by remember { mutableStateOf<ScheduleRoute>(ScheduleRoute.Calendar) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }

    when (val current = route) {
        ScheduleRoute.Calendar -> CalendarScheduleScreen(
            schedules = schedules,
            selectedDate = selectedDate,
            visibleMonth = visibleMonth,
            onSelectedDate = { selectedDate = it },
            onVisibleMonth = { visibleMonth = it },
            onAdd = { route = ScheduleRoute.Add },
            onOpen = { route = ScheduleRoute.Detail(it) },
            onStatus = onStatus,
            modifier = modifier
        )
        ScheduleRoute.Add -> ScheduleFormScreen(
            title = "일정 추가",
            initial = null,
            defaultDate = selectedDate,
            onCancel = { route = ScheduleRoute.Calendar },
            onSave = { form ->
                onAdd(form.title, form.startDate, form.endDate, form.startTime, form.endTime, form.isTodo, form.memo)
                selectedDate = form.startDate
                visibleMonth = YearMonth.from(form.startDate)
                route = ScheduleRoute.Calendar
            },
            modifier = modifier
        )
        is ScheduleRoute.Detail -> schedules.firstOrNull { it.id == current.id }?.let { item ->
            LaunchedEffect(item.id) {
                onLoadSuggestions(item)
            }
            ScheduleDetailScreen(
                item = item,
                onBack = { route = ScheduleRoute.Calendar },
                onEdit = { route = ScheduleRoute.Edit(item.id) },
                onStatus = onStatus,
                suggestions = if (suggestionItemId == item.id) scheduleSuggestions else emptyList(),
                suggestionLoading = suggestionLoading && suggestionItemId == item.id,
                onRefreshSuggestions = { onLoadSuggestions(item) },
                onOpenSuggestion = onOpenSuggestion,
                modifier = modifier
            )
        } ?: run { route = ScheduleRoute.Calendar }
        is ScheduleRoute.Edit -> schedules.firstOrNull { it.id == current.id }?.let { item ->
            ScheduleFormScreen(
                title = "일정 편집",
                initial = item,
                defaultDate = item.startDate,
                onCancel = { route = ScheduleRoute.Detail(item.id) },
                onSave = { form ->
                    onUpdate(
                        item.copy(
                            title = form.title,
                            memo = form.memo,
                            startDate = form.startDate,
                            endDate = form.endDate,
                            startTime = form.startTime,
                            endTime = form.endTime,
                            isTodo = form.isTodo
                        )
                    )
                    route = ScheduleRoute.Detail(item.id)
                },
                modifier = modifier
            )
        } ?: run { route = ScheduleRoute.Calendar }
    }
}

@Composable
private fun CalendarScheduleScreen(
    schedules: List<ScheduleItem>,
    selectedDate: LocalDate,
    visibleMonth: YearMonth,
    onSelectedDate: (LocalDate) -> Unit,
    onVisibleMonth: (YearMonth) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onStatus: (Long, TodoStatus) -> Unit,
    modifier: Modifier
) {
    val selectedItems = schedules.filter { it.isOnDate(selectedDate) }.sortedWith(compareBy({ it.startTime ?: LocalTime.MIN }, { it.title }))
    Screen("일정", "달력에서 날짜를 선택해 일정과 할 일을 확인하세요.", modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("${visibleMonth.year}.${visibleMonth.monthValue.toString().padStart(2, '0')}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row {
                    TextButton(onClick = { onVisibleMonth(visibleMonth.minusMonths(1)) }) { Text("이전") }
                    TextButton(onClick = { onVisibleMonth(visibleMonth.plusMonths(1)) }) { Text("다음") }
                }
            }
            MonthCalendar(visibleMonth, selectedDate, schedules, onSelectedDate)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("선택한 날짜", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(selectedDate.format(DateTimeFormatter.ISO_DATE), fontWeight = FontWeight.Bold)
                }
                Button(onClick = onAdd) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text("추가")
                }
            }
            if (selectedItems.isEmpty()) {
                Text("이 날짜에는 일정이 없어요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            selectedItems.forEach { item ->
                SwipeScheduleRow(item = item, onClick = { onOpen(item.id) }, onStatus = onStatus)
            }
        }
    }
}

@Composable
private fun MonthCalendar(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    schedules: List<ScheduleItem>,
    onSelectedDate: (LocalDate) -> Unit
) {
    val first = visibleMonth.atDay(1)
    val leading = first.dayOfWeek.value % 7
    val cells = buildList<LocalDate?> {
        repeat(leading) { add(null) }
        for (day in 1..visibleMonth.lengthOfMonth()) add(visibleMonth.atDay(day))
        while (size % 7 != 0) add(null)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach {
                Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                week.forEach { date ->
                    val count = date?.let { day -> schedules.count { it.isOnDate(day) } } ?: 0
                    val selected = date == selectedDate
                    Card(
                        onClick = { if (date != null) onSelectedDate(date) },
                        enabled = date != null,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                selected -> MaterialTheme.colorScheme.primary
                                count > 0 -> MaterialTheme.colorScheme.surfaceVariant
                                else -> MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Column(Modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(date?.dayOfMonth?.toString() ?: "")
                            if (count > 0) Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

private data class ScheduleFormState(
    val title: String,
    val memo: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val isTodo: Boolean
)

@Composable
private fun ScheduleFormScreen(
    title: String,
    initial: ScheduleItem?,
    defaultDate: LocalDate,
    onCancel: () -> Unit,
    onSave: (ScheduleFormState) -> Unit,
    modifier: Modifier
) {
    var itemTitle by remember { mutableStateOf(initial?.title ?: "") }
    var memo by remember { mutableStateOf(initial?.memo ?: "") }
    var startDate by remember { mutableStateOf(initial?.startDate?.toString() ?: defaultDate.toString()) }
    var endDate by remember { mutableStateOf(initial?.endDate?.toString() ?: defaultDate.toString()) }
    var startTime by remember { mutableStateOf(initial?.startTime?.toString() ?: "") }
    var endTime by remember { mutableStateOf(initial?.endTime?.toString() ?: "") }
    var isTodo by remember { mutableStateOf(initial?.isTodo ?: true) }
    var error by remember { mutableStateOf("") }

    Screen(title, "날짜는 yyyy-MM-dd, 시간은 HH:mm 형식으로 입력하세요.", modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(itemTitle, { itemTitle = it }, modifier = Modifier.fillMaxWidth(), label = { Text("제목") })
            OutlinedTextField(startDate, { startDate = it }, modifier = Modifier.fillMaxWidth(), label = { Text("시작 날짜") })
            OutlinedTextField(endDate, { endDate = it }, modifier = Modifier.fillMaxWidth(), label = { Text("종료 날짜") })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(startTime, { startTime = it }, modifier = Modifier.weight(1f), label = { Text("시작 시간") })
                OutlinedTextField(endTime, { endTime = it }, modifier = Modifier.weight(1f), label = { Text("종료 시간") })
            }
            OutlinedTextField(memo, { memo = it }, modifier = Modifier.fillMaxWidth(), minLines = 3, label = { Text("메모") })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AssistChip(onClick = { isTodo = true }, label = { Text(if (isTodo) "할 일 선택됨" else "할 일") })
                AssistChip(onClick = { isTodo = false }, label = { Text(if (!isTodo) "일정 선택됨" else "일정") })
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("취소") }
                Button(
                    onClick = {
                        val parsed = runCatching {
                            val parsedStart = LocalDate.parse(startDate)
                            val parsedEnd = LocalDate.parse(endDate)
                            ScheduleFormState(
                                title = itemTitle.ifBlank { "새 일정" },
                                memo = memo,
                                startDate = parsedStart,
                                endDate = if (parsedEnd.isBefore(parsedStart)) parsedStart else parsedEnd,
                                startTime = startTime.takeIf { it.isNotBlank() }?.let(LocalTime::parse),
                                endTime = endTime.takeIf { it.isNotBlank() }?.let(LocalTime::parse),
                                isTodo = isTodo
                            )
                        }
                        parsed.onSuccess(onSave).onFailure { error = "날짜 또는 시간 형식을 확인해 주세요." }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("저장") }
            }
        }
    }
}

@Composable
private fun ScheduleDetailScreen(
    item: ScheduleItem,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onStatus: (Long, TodoStatus) -> Unit,
    suggestions: List<AiSuggestion>,
    suggestionLoading: Boolean,
    onRefreshSuggestions: () -> Unit,
    onOpenSuggestion: (AiSuggestion) -> Unit,
    modifier: Modifier
) {
    Screen("상세", "일정 내용을 확인하고 편집할 수 있어요.", modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(item.dateLabel(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item.timeLabel(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AssistChip(onClick = {}, label = { Text(if (item.isTodo) "할 일 · ${item.todoStatus.label}" else "일정") })
                    if (item.memo.isNotBlank()) Text(item.memo)
                }
            }
            SwipeScheduleRow(item = item, onClick = {}, onStatus = onStatus)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("목록") }
                Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null)
                    Text("편집")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("AI 추천", fontWeight = FontWeight.Bold)
                IconButton(onClick = onRefreshSuggestions) {
                    if (suggestionLoading) CircularProgressIndicator() else Icon(Icons.Outlined.Refresh, contentDescription = "AI 추천 새로고침")
                }
            }
            if (suggestions.isEmpty() && !suggestionLoading) {
                Text("스케줄 성격을 분석한 추천을 준비할 수 있어요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            suggestions.forEach { suggestion ->
                SuggestionCard(suggestion = suggestion, onClick = { onOpenSuggestion(suggestion) })
            }
        }
    }
}

@Composable
private fun SwipeScheduleRow(
    item: ScheduleItem,
    onClick: () -> Unit,
    onStatus: (Long, TodoStatus) -> Unit
) {
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val threshold = 96f
    val backgroundColor = when {
        offset.value < 0 -> Color(0xFF1E7E57)
        offset.value > 0 -> Color(0xFF9C4D37)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val actionText = when {
        offset.value < 0 -> "완료"
        item.todoStatus == TodoStatus.Done -> "기본"
        else -> "취소됨"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(backgroundColor)
            .pointerInput(item.id, item.todoStatus) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            offset.snapTo((offset.value + dragAmount).coerceIn(-160f, 160f))
                        }
                    },
                    onDragEnd = {
                        val target = when {
                            offset.value <= -threshold -> TodoStatus.Done
                            offset.value >= threshold && item.todoStatus == TodoStatus.Done -> TodoStatus.Pending
                            offset.value >= threshold -> TodoStatus.Canceled
                            else -> null
                        }
                        scope.launch {
                            if (target != null && item.isTodo) onStatus(item.id, target)
                            offset.animateTo(0f, tween(220))
                        }
                    }
                )
            }
    ) {
        Text(
            actionText,
            modifier = Modifier
                .align(if (offset.value < 0) Alignment.CenterEnd else Alignment.CenterStart)
                .offset { IntOffset((offset.value / 2).roundToInt(), 0) }
                .padding(horizontal = 22.dp),
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Card(
            onClick = onClick,
            modifier = Modifier.offset { IntOffset(offset.value.roundToInt(), 0) },
            shape = MaterialTheme.shapes.medium
        ) {
            ScheduleRowContent(item)
        }
    }
}

@Composable
private fun ScheduleRowContent(item: ScheduleItem) {
    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.title, fontWeight = FontWeight.Bold)
            Text("${item.dateLabel()} · ${if (item.isTodo) item.todoStatus.label else "일정"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (item.memo.isNotBlank()) Text(item.memo, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (item.todoStatus == TodoStatus.Done) Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color(0xFF1E7E57))
        if (item.todoStatus == TodoStatus.Canceled) Icon(Icons.Outlined.Close, contentDescription = null, tint = Color(0xFF9C4D37))
    }
}

@Composable
private fun StressScreen(
    signals: StressSignals,
    analysis: StressAnalysis,
    loading: Boolean,
    managementSuggestions: List<AiSuggestion>,
    managementLoading: Boolean,
    message: String,
    onRequestPermissions: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshManagement: () -> Unit,
    onOpenSuggestion: (AiSuggestion) -> Unit,
    modifier: Modifier
) {
    Screen("스트레스", "Health Connect 심박과 수면 신호로 긴장도와 회복 방법을 확인해요.", modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(analysis.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(if (analysis.score == 0) "점수 대기" else "${analysis.score}/100", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(analysis.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRequestPermissions, modifier = Modifier.weight(1f)) {
                    Text("심박·수면 권한 연결")
                }
                IconButton(onClick = onRefresh) {
                    if (loading) CircularProgressIndicator() else Icon(Icons.Outlined.Refresh, contentDescription = "새로고침")
                }
            }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.secondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("심박수", signals.heartRateAverage.format(0), "${signals.heartRateCount}개", Modifier.weight(1f))
                SummaryCard("안정시", signals.restingHeartRateLatest.format(0), "${signals.restingHeartRateCount}개", Modifier.weight(1f))
                SummaryCard("HRV", signals.hrvLatest.format(1), "${signals.hrvCount}개", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("최근 수면", signals.sleepHoursLatest.format(1), "시간", Modifier.weight(1f))
                SummaryCard("평균 수면", signals.sleepHoursAverage.format(1), "${signals.sleepSessionCount}회 기록", Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("관리 제안", fontWeight = FontWeight.Bold)
                    Text("최근 2주 헬스 데이터와 오늘 기준 앞뒤 2주 일정을 함께 봅니다.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onRefreshManagement) {
                    if (managementLoading) CircularProgressIndicator() else Icon(Icons.Outlined.Refresh, contentDescription = "관리 제안 새로고침")
                }
            }
            if (managementSuggestions.isEmpty() && !managementLoading) {
                analysis.recommendations.forEach { recommendation ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(recommendation, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            managementSuggestions.forEach { suggestion ->
                SuggestionCard(suggestion = suggestion, onClick = { onOpenSuggestion(suggestion) })
            }
        }
    }
}

@Composable
private fun ChatScreen(
    messages: List<ChatMessage>,
    loading: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier
) {
    var text by remember { mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("코치", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                ChatBubble(message)
            }
        }
        if (loading) Text("답변을 작성하고 있어요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("무엇이든 물어보기") }
            )
            IconButton(
                onClick = {
                    onSend(text)
                    text = ""
                },
                enabled = !loading
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "전송")
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, detail: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text(value, fontWeight = FontWeight.Bold)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SuggestionCard(suggestion: AiSuggestion, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(suggestion.title, fontWeight = FontWeight.Bold)
            Text("눌러서 코치에게 이어서 물어보기", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            AssistChip(onClick = {}, label = { Text(if (isUser) "나" else "LifeCoach") })
            Spacer(Modifier.height(6.dp))
            Text(message.content)
        }
    }
}

private fun ScheduleItem.dateLabel(): String {
    return if (startDate == endDate) {
        startDate.format(DateTimeFormatter.ISO_DATE)
    } else {
        "${startDate.format(DateTimeFormatter.ISO_DATE)} - ${endDate.format(DateTimeFormatter.ISO_DATE)}"
    }
}

private fun ScheduleItem.timeLabel(): String {
    return when {
        startTime != null && endTime != null -> "$startTime - $endTime"
        startTime != null -> startTime.toString()
        else -> "종일"
    }
}

private fun Double?.format(digits: Int): String {
    return this?.let { "%.${digits}f".format(it) } ?: "-"
}
