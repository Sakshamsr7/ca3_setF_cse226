package com.example.ca_cse226

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// 1. PARENT & CHILD TABLES
@Entity
data class Department(
    @PrimaryKey val deptId: Int,
    val deptName: String
)

@Entity
data class Student(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val deptId: Int // Links child student to parent department
)

// 2. ONE-TO-MANY RELATION WRAPPER
data class DeptWithStudents(
    @Embedded val dept: Department,
    @Relation(parentColumn = "deptId", entityColumn = "deptId")
    val students: List<Student>
)

@Dao
interface DeptDao {
    @Transaction
    @Query("SELECT * FROM Department")
    fun getAll(): Flow<List<DeptWithStudents>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDept(dept: Department)

    @Insert
    suspend fun insertStudent(student: Student)
}

@Database(entities = [Department::class, Student::class], version = 1)
abstract class CollegeDb : RoomDatabase() {
    abstract fun dao(): DeptDao
}

// 3. VIEWMODEL (Converts cold Flow into hot StateFlow)
class DeptViewModel(private val dao: DeptDao) : ViewModel() {
    val deptList: StateFlow<List<DeptWithStudents>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addSample() = viewModelScope.launch {
        dao.insertDept(Department(1, "CSE"))
        dao.insertStudent(Student(name = "Arsalan", deptId = 1))
        dao.insertStudent(Student(name = "Aman", deptId = 1))
    }
}

class SetFActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = Room.databaseBuilder(this, CollegeDb::class.java, "college_db").build()
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(c: Class<T>) = DeptViewModel(db.dao()) as T
        }
        setContent {
            MaterialTheme { DeptScreen(viewModel(factory = factory)) }
        }
    }
}

@Composable
fun DeptScreen(vm: DeptViewModel) {
    val list by vm.deptList.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = vm::addSample) { Text("Load Sample Dept & Students") }

        LazyColumn {
            items(list, key = { it.dept.deptId }) { item ->
                Text(item.dept.deptName, style = MaterialTheme.typography.titleMedium)
                item.students.forEach { Text("  - ${it.name}") }
            }
        }
    }
}