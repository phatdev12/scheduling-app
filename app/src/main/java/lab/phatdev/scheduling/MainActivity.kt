package lab.phatdev.scheduling

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import lab.phatdev.scheduling.ui.theme.SchedulingTheme
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class ReminderItem(
    val id: String,
    val name: String,
    val intervalMinutes: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SchedulingTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ReminderScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun ReminderScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(ReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
    }
    val reminders = remember {
        mutableStateListOf<ReminderItem>().apply {
            addAll(loadReminders(prefs))
        }
    }

    var reminderNameText by rememberSaveable { mutableStateOf("") }
    var intervalText by rememberSaveable { mutableStateOf("60") }
    var statusText by rememberSaveable { mutableStateOf("") }
    var pendingReminder by remember { mutableStateOf<ReminderItem?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val reminder = pendingReminder
        if (granted && reminder != null) {
            ReminderScheduler.schedule(
                context = context,
                reminderId = reminder.id,
                intervalMinutes = reminder.intervalMinutes,
                reminderName = reminder.name
            )
            reminders.add(reminder)
            saveReminders(prefs, reminders)
            statusText = context.getString(
                R.string.status_reminder_scheduled,
                reminder.name,
                reminder.intervalMinutes.toInt()
            )
        } else {
            statusText = context.getString(R.string.status_permission_denied)
        }
        pendingReminder = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = context.getString(R.string.title_water_reminder),
            style = MaterialTheme.typography.headlineSmall
        )

        OutlinedTextField(
            value = reminderNameText,
            onValueChange = { reminderNameText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(context.getString(R.string.label_reminder_name)) },
            placeholder = { Text(context.getString(R.string.hint_reminder_name)) },
            singleLine = true
        )

        OutlinedTextField(
            value = intervalText,
            onValueChange = { intervalText = it.filter(Char::isDigit) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(context.getString(R.string.label_interval_minutes)) },
            placeholder = { Text(context.getString(R.string.hint_interval_minutes)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )

        Button(
            onClick = {
                val name = reminderNameText.trim()
                if (name.isBlank()) {
                    statusText = context.getString(R.string.status_invalid_name)
                    return@Button
                }

                val minutes = intervalText.toLongOrNull()
                if (minutes == null || minutes < 15) {
                    statusText = context.getString(R.string.status_invalid_interval)
                    return@Button
                }

                val reminder = ReminderItem(
                    id = System.currentTimeMillis().toString(),
                    name = name,
                    intervalMinutes = minutes
                )

                val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED

                if (needsPermission) {
                    pendingReminder = reminder
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ReminderScheduler.schedule(
                        context = context,
                        reminderId = reminder.id,
                        intervalMinutes = reminder.intervalMinutes,
                        reminderName = reminder.name
                    )
                    reminders.add(reminder)
                    saveReminders(prefs, reminders)
                    statusText = context.getString(
                        R.string.status_reminder_scheduled,
                        reminder.name,
                        reminder.intervalMinutes.toInt()
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = context.getString(R.string.action_add_reminder))
        }

        if (statusText.isNotBlank()) {
            Text(text = statusText)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(reminders, key = { it.id }) { reminder ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reminder.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = context.getString(
                                    R.string.reminder_interval_info,
                                    reminder.intervalMinutes.toInt()
                                )
                            )
                        }
                        Button(
                            onClick = {
                                ReminderScheduler.cancel(context, reminder.id)
                                reminders.remove(reminder)
                                saveReminders(prefs, reminders)
                                statusText = context.getString(
                                    R.string.status_reminder_deleted,
                                    reminder.name
                                )
                            },
                            modifier = Modifier.width(88.dp)
                        ) {
                            Text(text = context.getString(R.string.action_delete_reminder))
                        }
                    }
                }
            }
        }
    }
}

private fun loadReminders(prefs: SharedPreferences): List<ReminderItem> {
    val raw = prefs.getString(ReminderScheduler.KEY_REMINDERS_JSON, "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name")
                val minutes = obj.optLong("intervalMinutes")
                if (id.isNotBlank() && name.isNotBlank() && minutes >= 15) {
                    add(ReminderItem(id = id, name = name, intervalMinutes = minutes))
                }
            }
        }
    } catch (_: JSONException) {
        emptyList()
    }
}

private fun saveReminders(
    prefs: SharedPreferences,
    reminders: List<ReminderItem>
) {
    val jsonArray = JSONArray()
    reminders.forEach { reminder ->
        jsonArray.put(
            JSONObject()
                .put("id", reminder.id)
                .put("name", reminder.name)
                .put("intervalMinutes", reminder.intervalMinutes)
        )
    }
    prefs.edit().putString(ReminderScheduler.KEY_REMINDERS_JSON, jsonArray.toString()).apply()
}

@Preview(showBackground = true)
@Composable
fun ReminderScreenPreview() {
    SchedulingTheme {
        ReminderScreen()
    }
}
