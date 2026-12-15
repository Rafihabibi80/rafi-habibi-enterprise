package com.rafihabibi.enterprise

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Entity(tableName = "business_records")
data class BusinessRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String,
    val amount: Double,
    val note: String = ""
)

@Dao
interface BusinessDao {
    @Query("SELECT * FROM business_records ORDER BY id DESC")
    fun getAllRecords(): Flow<List<BusinessRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: BusinessRecord)

    @Delete
    suspend fun deleteRecord(record: BusinessRecord)
}

@Database(entities = [BusinessRecord::class], version = 1, exportSchema = false)
abstract class EnterpriseDatabase : RoomDatabase() {
    abstract fun businessDao(): BusinessDao

    companion object {
        @Volatile
        private var INSTANCE: EnterpriseDatabase? = null

        fun getDatabase(context: Context): EnterpriseDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    EnterpriseDatabase::class.java,
                    "rafi_habibi_enterprise_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class EnterpriseViewModel(private val dao: BusinessDao) : ViewModel() {
    val records: StateFlow<List<BusinessRecord>> = dao.getAllRecords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addRecord(title: String, category: String, amountText: String, note: String) {
        val cleanTitle = title.trim()
        val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
        if (cleanTitle.isEmpty()) return

        viewModelScope.launch {
            dao.insertRecord(
                BusinessRecord(
                    title = cleanTitle,
                    category = category.trim().ifEmpty { "General" },
                    amount = parsedAmount,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteRecord(record: BusinessRecord) {
        viewModelScope.launch {
            dao.deleteRecord(record)
        }
    }
}

class EnterpriseViewModelFactory(private val dao: BusinessDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EnterpriseViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EnterpriseViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RafiHabibiEnterpriseApp() {
    val context = LocalContext.current
    val database = remember { EnterpriseDatabase.getDatabase(context) }
    val vm: EnterpriseViewModel = viewModel(
        factory = EnterpriseViewModelFactory(database.businessDao())
    )

    val records by vm.records.collectAsState()
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Sales") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val totalBalance = remember(records) {
        records.sumOf { it.amount }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Rafi Habibi Enterprise",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Total Balance / Summary",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = String.format("%.2f", totalBalance),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Records count: ${records.size}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Item / Transaction Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    vm.addRecord(title, category, amount, note)
                    title = ""
                    amount = ""
                    note = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Record")
            }

            HorizontalDivider()

            Text(
                text = "Saved Records",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(records, key = { it.id }) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "${item.category} • ${String.format("%.2f", item.amount)}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            TextButton(onClick = { vm.deleteRecord(item) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}
