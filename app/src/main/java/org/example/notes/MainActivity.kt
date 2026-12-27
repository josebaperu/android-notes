package org.example.notes

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.example.notes.ui.NotesRoot
import org.example.notes.ui.NotesViewModel

class MainActivity : ComponentActivity() {
    private val vm: NotesViewModel by viewModels {
        viewModelFactory {
            initializer {
                NotesViewModel(
                    this[APPLICATION_KEY] as Application,
                    createSavedStateHandle()
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NotesRoot(vm) }
    }

    override fun onStop() {
        vm.flush()
        super.onStop()
    }
}
