package com.example.studytime

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.studytime.data.Task
import com.example.studytime.ui.*
import com.example.studytime.ui.theme.STUDYTIMETheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// region Core App Structure
sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object StudyBox : Screen("study_box", "Study Box", Icons.Outlined.Home)
    object Tasks : Screen("tasks", "Tasks", Icons.Outlined.Task)
    object StudyRooms : Screen("rooms", "Study Rooms", Icons.Outlined.School)
    object History : Screen("history", "History", Icons.Outlined.History)
    object Notepad : Screen("notepad", "Notepad", Icons.Filled.EditNote)
    object QuickLinks : Screen("quick_links", "Quick Links", Icons.Filled.Link)
    object Planner : Screen("planner", "Planner", Icons.Outlined.DateRange)
    object Documents : Screen("documents", "Documents", Icons.Filled.Description)
}

data class Ambiance(val name: String, val icon: ImageVector, val soundResId: Int)

enum class TimerMode {
    FOCUS, BREAK
}

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(this, "Notification permission denied. You won't get reminders.", Toast.LENGTH_LONG).show()
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        askNotificationPermission()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            STUDYTIMETheme {
                SmartStudyNavApp(intent = intent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun SmartStudyNavApp(intent: Intent) {
    val navController = rememberNavController()
    val tasksViewModel: TasksViewModel = viewModel(
        factory = TasksViewModelFactory(LocalContext.current.applicationContext as Application)
    )

    val bottomBarScreens = listOf(
        Screen.StudyBox,
        Screen.Tasks,
        Screen.StudyRooms,
        Screen.History
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                bottomBarScreens.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) },
                        selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        AppNavHost(
            navController = navController,
            tasksViewModel = tasksViewModel,
            modifier = Modifier.padding(innerPadding)
        )
    }

    LaunchedEffect(intent) {
        val taskId = intent.getStringExtra("TASK_ID")
        if (taskId != null) {
            navController.navigate("task_room/$taskId")
            intent.removeExtra("TASK_ID")
        }
    }
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    tasksViewModel: TasksViewModel,
    modifier: Modifier = Modifier
) {
    val tasks by tasksViewModel.tasks.collectAsState()

    NavHost(
        navController = navController,
        startDestination = Screen.StudyBox.route,
        modifier = modifier
    ) {
        composable(Screen.StudyBox.route) {
            StudyBoxScreen(navController = navController)
        }
        composable(Screen.Tasks.route) {
            TasksScreen(
                tasks = tasks,
                viewModel = tasksViewModel,
                navController = navController
            )
        }
        composable(Screen.Planner.route) {
            PlannerScreen(navController = navController, tasksViewModel = tasksViewModel)
        }
        composable(Screen.StudyRooms.route) {
            StudyRoomScreen(navController = navController)
        }
        composable(Screen.History.route) {
            HistoryScreen(tasks = tasks, navController = navController)
        }
        composable(Screen.Notepad.route) {
            NotepadScreen(navController = navController)
        }
        composable(Screen.QuickLinks.route) {
            QuickLinksScreen(navController = navController)
        }
        composable(Screen.Documents.route) {
            DocumentsScreen(navController = navController)
        }

        composable(
            route = "detail/{taskId}",
            arguments = listOf(navArgument("taskId") { type = NavType.StringType })
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getString("taskId")
            val task = tasks.find { it.id == taskId }
            if (task != null) {
                TaskDetailScreen(task = task, viewModel = tasksViewModel, navController = navController)
            }
        }
        composable(
            route = "task_room/{taskId}",
            arguments = listOf(navArgument("taskId") { type = NavType.StringType })
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getString("taskId")
            val task = tasks.find { it.id == taskId }
            if (task != null) {
                TaskRoomScreen(task = task, navController = navController)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Task not found.") }
            }
        }
    }
}
// endregion

// region Screens

@Composable
fun GradientBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier.background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    MaterialTheme.colorScheme.background
                )
            )
        )
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(navController: NavController, tasksViewModel: TasksViewModel) {
    val plannerViewModel: PlannerViewModel = viewModel()
    val plannerState by plannerViewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Study Planner") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (val state = plannerState) {
                is PlannerUiState.Initial -> {
                    LaunchedEffect(Unit) {
                        val incompleteTasks = tasksViewModel.currentTasks.filter { !it.isCompleted }
                        plannerViewModel.generateStudyPlan(incompleteTasks)
                    }
                    CircularProgressIndicator()
                }
                is PlannerUiState.Loading -> {
                    CircularProgressIndicator()
                }
                is PlannerUiState.Success -> {
                    Column(modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())) {
                        Text(
                            text = state.outputText,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                is PlannerUiState.Error -> {
                    Text(
                        text = state.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun StudyBoxScreen(navController: NavController) {
    GradientBox(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Study Box",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your central hub for study materials.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(span = { GridItemSpan(2) }) {
                    FeatureCard(
                        title = "Notepad",
                        description = "Jot down quick notes & ideas",
                        icon = Icons.Filled.EditNote,
                        size = FeatureCardSize.LARGE,
                        onClick = { navController.navigate(Screen.Notepad.route) }
                    )
                }
                item {
                    FeatureCard(
                        title = "Documents",
                        description = "Store PDFs & files",
                        icon = Icons.Filled.Description,
                        size = FeatureCardSize.SMALL,
                        onClick = { navController.navigate(Screen.Documents.route) }
                    )
                }
                item {
                    FeatureCard(
                        title = "Quick Links",
                        description = "Save websites",
                        icon = Icons.Filled.Link,
                        size = FeatureCardSize.SMALL,
                        onClick = { navController.navigate(Screen.QuickLinks.route) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotepadScreen(navController: NavController) {
    var notes by remember { mutableStateOf("Start typing your notes here...") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notepad") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Your Notes") },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLinksScreen(navController: NavController) {
    val context = LocalContext.current
    val viewModel: QuickLinksViewModel = viewModel(
        factory = QuickLinksViewModelFactory(context.applicationContext as Application)
    )
    val links by viewModel.links.collectAsState()
    var showAddLinkDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quick Links") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddLinkDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add Link")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (links.isEmpty()) {
                item {
                    Text(
                        text = "No links saved yet. Tap the '+' button to add one.",
                        modifier = Modifier.padding(32.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                items(links.toList()) { link ->
                    LinkItem(
                        link = link,
                        onDelete = { viewModel.deleteLink(link) }
                    )
                }
            }
        }
    }

    if (showAddLinkDialog) {
        AddLinkDialog(
            onDismissRequest = { showAddLinkDialog = false },
            onLinkAdded = { newLink ->
                viewModel.addLink(newLink)
                showAddLinkDialog = false
            }
        )
    }
}

@Composable
fun LinkItem(link: String, onDelete: () -> Unit) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        Toast
                            .makeText(context, "Could not open link", Toast.LENGTH_SHORT)
                            .show()
                    }
                }
                .padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = link,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 16.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete link")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddLinkDialog(onDismissRequest: () -> Unit, onLinkAdded: (String) -> Unit) {
    var linkText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Add New Link") },
        text = {
            OutlinedTextField(
                value = linkText,
                onValueChange = { linkText = it },
                label = { Text("https://www.example.com") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = { onLinkAdded(linkText) },
                enabled = linkText.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        }
    )
}

enum class FeatureCardSize {
    SMALL, LARGE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    size: FeatureCardSize,
    onClick: () -> Unit
) {
    val cardModifier = when (size) {
        FeatureCardSize.SMALL -> Modifier.aspectRatio(1f)
        FeatureCardSize.LARGE -> Modifier
            .fillMaxWidth()
            .height(140.dp)
    }

    Card(
        modifier = cardModifier.clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    tasks: List<Task>,
    viewModel: TasksViewModel,
    navController: NavController
) {
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add Task")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "All Tasks", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            if (tasks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No tasks yet! Tap the '+' button to add one.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = tasks, key = { it.id }) { task ->
                        TaskItem(
                            task = task,
                            onCheckedChange = { isCompleted ->
                                viewModel.updateTask(
                                    taskId = task.id,
                                    newName = task.name,
                                    isCompleted = isCompleted,
                                    newTotalTime = task.totalTimeStudiedSeconds
                                )
                            },
                            onDelete = { viewModel.deleteTask(task.id) },
                            modifier = Modifier
                                .clickable { navController.navigate("detail/${task.id}") }
                        )
                    }
                }
            }
        }

        if (showDialog) {
            AddTaskDialog(
                onDismissRequest = { showDialog = false },
                onTaskAdded = { taskName ->
                    viewModel.addTask(taskName)
                    showDialog = false
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(tasks: List<Task>, navController: NavController) {
    val completedTasks = tasks.filter { it.isCompleted }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("AI Planner") },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "AI Planner") },
                onClick = { navController.navigate(Screen.Planner.route) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Completed Tasks", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            if (completedTasks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "You haven't completed any tasks yet!",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = completedTasks, key = { it.id }) { task ->
                        HistoryItem(task = task, onClick = {
                            navController.navigate("detail/${task.id}")
                        })
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(task: Task, viewModel: TasksViewModel, navController: NavController) {
    val context = LocalContext.current
    var editedName by remember(task.id) { mutableStateOf(task.name) }
    var isCompleted by remember(task.id) { mutableStateOf(task.isCompleted) }

    fun onSaveChanges() {
        viewModel.updateTask(
            taskId = task.id,
            newName = editedName,
            isCompleted = isCompleted,
            newTotalTime = task.totalTimeStudiedSeconds
        )
        navController.popBackStack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Task") },
                navigationIcon = {
                    IconButton(onClick = { onSaveChanges() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back and Save")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TextField(
                value = editedName,
                onValueChange = { editedName = it },
                label = { Text("Task Name") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Completed", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = isCompleted, onCheckedChange = { isCompleted = it })
            }
            AlarmPicker(
                onTimeSelected = { calendar ->
                    callSetAlarm(context, task.copy(name = editedName), calendar)
                }
            )
            Spacer(modifier = Modifier.weight(1f))
            Button(onClick = { onSaveChanges() }) {
                Text("Save Changes")
            }
        }
    }
}

@Composable
fun StudyRoomScreen(navController: NavController) {
    val context = LocalContext.current
    val viewModel: TasksViewModel = viewModel(factory = TasksViewModelFactory(context.applicationContext as Application))
    val tasks by viewModel.tasks.collectAsState()
    val availableTasks = tasks.filter { !it.isCompleted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "Study Rooms", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Enter a focus session for any of your pending tasks.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (availableTasks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No study rooms available.\nGo to the Tasks screen and add a task first!",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(availableTasks) { task ->
                    StudyRoomItem(task = task, navController = navController)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskRoomScreen(task: Task, navController: NavController) {
    val context = LocalContext.current
    val tasksViewModel: TasksViewModel = viewModel(factory = TasksViewModelFactory(context.applicationContext as Application))
    val generativeViewModel: GenerativeViewModel = viewModel(factory = GenerativeViewModelFactory())
    val aiState by generativeViewModel.uiState.collectAsState()

    var sessionLengthMinutes by remember { mutableStateOf(25) }
    val breakLengthMinutes = 5
    var timeLeft by remember { mutableStateOf(sessionLengthMinutes * 60) }
    var isTimerRunning by remember { mutableStateOf(false) }
    var timerMode by remember { mutableStateOf(TimerMode.FOCUS) }
    var showBreakDialog by remember { mutableStateOf(false) }
    var isDndEnabled by remember { mutableStateOf(false) }

    // State for the song player
    val songPlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    var selectedSongUri by remember { mutableStateOf<Uri?>(null) }
    var isSongPlaying by remember { mutableStateOf(false) }

    val currentTaskState by tasksViewModel.tasks.collectAsState()
    val currentTask = remember(currentTaskState, task.id) {
        currentTaskState.find { it.id == task.id } ?: task
    }

    // File picker launcher
    val songPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedSongUri = it
            // Release any existing player
            songPlayer.value?.release()
            // Create a new player with the selected song
            songPlayer.value = MediaPlayer.create(context, it).apply {
                setOnCompletionListener {
                    // Reset state when song finishes
                    isSongPlaying = false
                }
            }
            // Automatically start playing
            songPlayer.value?.start()
            isSongPlaying = true
        }
    }

    // Clean up media player on exit
    DisposableEffect(Unit) {
        onDispose {
            songPlayer.value?.release()
            songPlayer.value = null
            if (isDndEnabled) setDndMode(context, false)
        }
    }

    LaunchedEffect(key1 = timeLeft, key2 = isTimerRunning) {
        if (isTimerRunning && timeLeft > 0) {
            delay(1000L)
            timeLeft--
        } else if (isTimerRunning && timeLeft == 0) {
            isTimerRunning = false
            if (timerMode == TimerMode.FOCUS) {
                val sessionTimeInSeconds = (sessionLengthMinutes * 60).toLong()
                val newTotalTime = currentTask.totalTimeStudiedSeconds + sessionTimeInSeconds
                tasksViewModel.updateTask(
                    taskId = currentTask.id,
                    newName = currentTask.name,
                    isCompleted = currentTask.isCompleted,
                    newTotalTime = newTotalTime
                )
                showBreakDialog = true
            } else {
                timerMode = TimerMode.FOCUS
                timeLeft = sessionLengthMinutes * 60
            }
        }
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentTask.name) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Total Time Studied: ${currentTask.totalTimeStudiedSeconds / 60} min",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))

            val totalTime = if (timerMode == TimerMode.FOCUS) sessionLengthMinutes * 60 else breakLengthMinutes * 60
            FocusTimer(
                timeLeft = timeLeft,
                totalTime = totalTime,
                timerMode = timerMode,
                modifier = Modifier.size(250.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            if (!isTimerRunning && timerMode == TimerMode.FOCUS && timeLeft == sessionLengthMinutes * 60) {
                SessionLengthPicker(
                    selectedMinutes = sessionLengthMinutes,
                    onMinutesSelected = { newMinutes ->
                        sessionLengthMinutes = newMinutes
                        timeLeft = newMinutes * 60
                    }
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(onClick = { isTimerRunning = !isTimerRunning }) {
                    Text(if (isTimerRunning) "Pause" else "Start", fontSize = 18.sp)
                }
                Button(
                    onClick = {
                        isTimerRunning = false
                        timerMode = TimerMode.FOCUS
                        timeLeft = sessionLengthMinutes * 60
                    },
                    enabled = timeLeft < sessionLengthMinutes * 60 || timerMode == TimerMode.BREAK
                ) {
                    Text("Reset", fontSize = 18.sp)
                }
            }
            Spacer(modifier = Modifier.height(32.dp))

            // ✅✅✅ START: SONG PLAYER UI ✅✅✅
            SongPlayer(
                selectedSongUri = selectedSongUri,
                isPlaying = isSongPlaying,
                onPlayPauseClicked = {
                    songPlayer.value?.let { player ->
                        if (player.isPlaying) {
                            player.pause()
                            isSongPlaying = false
                        } else {
                            player.start()
                            isSongPlaying = true
                        }
                    }
                },
                onSelectSongClicked = {
                    // Launch the file picker
                    songPickerLauncher.launch("audio/*")
                }
            )
            // ✅✅✅ END: SONG PLAYER UI ✅✅✅

            Spacer(modifier = Modifier.height(16.dp))
            AiChatBox(
                uiState = aiState,
                onAskClicked = { prompt -> generativeViewModel.generateContent(prompt) }
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Do Not Disturb", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = isDndEnabled,
                    onCheckedChange = { checked ->
                        isDndEnabled = checked
                        setDndMode(context, checked)
                    }
                )
            }
            // Removed Ambiance Player for simplicity, can be added back if needed.
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showBreakDialog) {
        AlertDialog(
            onDismissRequest = { showBreakDialog = false },
            title = { Text("Great Job!") },
            text = { Text("You've completed a focus session. Time for a 5-minute break!") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBreakDialog = false
                        timerMode = TimerMode.BREAK
                        timeLeft = breakLengthMinutes * 60
                        isTimerRunning = true
                    }
                ) { Text("Start Break") }
            },
            dismissButton = {
                TextButton(onClick = { showBreakDialog = false }) { Text("Skip") }
            }
        )
    }
}
// endregion

// region UI Components
@Composable
fun TaskItem(task: Task, onCheckedChange: (Boolean) -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(
                    text = task.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                )
            }
            Checkbox(checked = task.isCompleted, onCheckedChange = onCheckedChange)
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete Task")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskDialog(onDismissRequest: () -> Unit, onTaskAdded: (String) -> Unit) {
    var newTaskName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                onClick = { if (newTaskName.isNotBlank()) onTaskAdded(newTaskName) },
                enabled = newTaskName.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismissRequest) { Text("Cancel") } },
        title = { Text("New Task") },
        text = {
            TextField(
                value = newTaskName,
                onValueChange = { newTaskName = it },
                placeholder = { Text("Enter task name") },
                singleLine = true
            )
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun HistoryItem(task: Task, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Completed Task",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = TextDecoration.LineThrough
                )
                Text(
                    text = "Total Studied: ${task.totalTimeStudiedSeconds / 60} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun StudyRoomItem(task: Task, navController: NavController) {
    val totalMinutesStudied = task.totalTimeStudiedSeconds / 60
    Card(
        modifier = Modifier.fillMaxWidth().clickable { navController.navigate("task_room/${task.id}") },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.School,
                contentDescription = "Study Room Icon",
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = task.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (totalMinutesStudied > 0) {
                    Text(
                        text = "Total Studied: $totalMinutesStudied min",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "Tap to start focus session",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Enter study room")
        }
    }
}

@Composable
fun AlarmPicker(onTimeSelected: (Calendar) -> Unit) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }

    Button(onClick = { showDialog = true }) {
        Text("Set / Change Reminder")
    }

    if (showDialog) {
        val calendar = Calendar.getInstance()
        DisposableEffect(Unit) {
            val timePickerDialog = TimePickerDialog(
                context,
                { _, hour: Int, minute: Int ->
                    val newCalendar = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                    }
                    onTimeSelected(newCalendar)
                    showDialog = false
                },
                calendar.get(Calendar.HOUR_OF_DAY),
                calendar.get(Calendar.MINUTE),
                false // Use 12-hour format if true
            )
            timePickerDialog.setOnCancelListener { showDialog = false }
            timePickerDialog.show()
            onDispose { timePickerDialog.dismiss() }
        }
    }
}

@Composable
fun SessionLengthPicker(selectedMinutes: Int, onMinutesSelected: (Int) -> Unit) {
    val options = listOf(1, 25, 50, 90)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Focus Session", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { minutes ->
                OutlinedButton(
                    onClick = { onMinutesSelected(minutes) },
                    colors = if (minutes == selectedMinutes) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    else ButtonDefaults.outlinedButtonColors()
                ) {
                    Text("$minutes min")
                }
            }
        }
    }
}
// endregion

// region Timer and AI

// ✅✅✅ START: NEW SONGLPLAYER COMPOSABLE ✅✅✅
@Composable
fun SongPlayer(
    selectedSongUri: Uri?,
    isPlaying: Boolean,
    onPlayPauseClicked: () -> Unit,
    onSelectSongClicked: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.MusicNote, "Music Icon", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Study Music", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (selectedSongUri == null) {
                Button(onClick = onSelectSongClicked) {
                    Text("Select a Song")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Button to change the song
                    TextButton(onClick = onSelectSongClicked) {
                        Text("Change Song")
                    }

                    // Play/Pause button
                    IconButton(onClick = onPlayPauseClicked, modifier = Modifier.size(56.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.fillMaxSize(),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
// ✅✅✅ END: NEW SONGLPLAYER COMPOSABLE ✅✅✅


@Composable
fun FocusTimer(timeLeft: Int, totalTime: Int, timerMode: TimerMode, modifier: Modifier = Modifier) {
    val minutes = (timeLeft / 60).toString().padStart(2, '0')
    val seconds = (timeLeft % 60).toString().padStart(2, '0')
    val progress = if (totalTime > 0) (timeLeft.toFloat() / totalTime.toFloat()) else 0f
    val animatedProgress by animateFloatAsState(targetValue = progress, label = "TimerProgress")
    val focusColor = MaterialTheme.colorScheme.primary
    val breakColor = Color(0xFF63A375)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor by animateColorAsState(
        targetValue = if (timerMode == TimerMode.FOCUS) focusColor else breakColor,
        label = "ProgressColor"
    )

    Box(
        modifier = modifier.drawBehind {
            drawTimerArc(progress, progressColor, trackColor)
        },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$minutes:$seconds",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold
            )
            if (timerMode == TimerMode.BREAK) {
                Text(
                    text = "Break Time",
                    style = MaterialTheme.typography.titleMedium,
                    color = progressColor
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatBox(uiState: UiState, onAskClicked: (String) -> Unit) {
    var prompt by remember { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.QuestionAnswer, "AI Assistant Icon", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI Study Assistant", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Ask a question...") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { if (prompt.isNotBlank()) onAskClicked(prompt) },
                modifier = Modifier.align(Alignment.End),
                enabled = prompt.isNotBlank() && uiState !is UiState.Loading
            ) { Text("Ask") }
            when (uiState) {
                is UiState.Loading -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                is UiState.Success -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(uiState.outputText, style = MaterialTheme.typography.bodyMedium)
                }
                is UiState.Error -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(uiState.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                is UiState.Initial -> {}
            }
        }
    }
}

fun callSetAlarm(context: Context, task: Task, calendar: Calendar) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
        setAlarm(context, task, calendar)
    } else {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("TASK_NAME", task.name)
            putExtra("TASK_ID", task.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, task.id.hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
        val timeFormat = SimpleDateFormat("h:mm a, EEE", Locale.getDefault())
        Toast.makeText(context, "Reminder for '${task.name}' set for ${timeFormat.format(calendar.time)}", Toast.LENGTH_LONG).show()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            Toast.makeText(context, "For precise reminders, please grant the permission.", Toast.LENGTH_LONG).show()
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).also { context.startActivity(it) }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
fun setAlarm(context: Context, task: Task, calendar: Calendar) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, AlarmReceiver::class.java).apply {
        putExtra("TASK_NAME", task.name)
        putExtra("TASK_ID", task.id)
    }
    val pendingIntent = PendingIntent.getBroadcast(
        context, task.id.hashCode(), intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
    val timeFormat = SimpleDateFormat("h:mm a, EEE", Locale.getDefault())
    Toast.makeText(context, "Reminder for '${task.name}' set for ${timeFormat.format(calendar.time)}", Toast.LENGTH_LONG).show()
}

private fun setDndMode(context: Context, enabled: Boolean) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            Toast.makeText(context, "DND permission needed. Please enable it in settings.", Toast.LENGTH_SHORT).show()
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        if (enabled) {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            Toast.makeText(context, "Do Not Disturb ON", Toast.LENGTH_SHORT).show()
        } else {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            Toast.makeText(context, "Do Not Disturb OFF", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun DrawScope.drawTimerArc(progress: Float, progressColor: Color, trackColor: Color) {
    drawArc(
        color = trackColor,
        startAngle = 270f,
        sweepAngle = 360f,
        useCenter = false,
        style = Stroke(width = 30f, cap = StrokeCap.Round),
    )
    drawArc(
        color = progressColor,
        startAngle = 270f,
        sweepAngle = progress * 360f,
        useCenter = false,
        style = Stroke(width = 30f, cap = StrokeCap.Round),
    )
}
// endregion

@Preview(showBackground = true)
@Composable
fun SmartStudyPreview() {
    STUDYTIMETheme {
        StudyBoxScreen(navController = rememberNavController())
    }
}

