package br.com.fpagency.fpedit.domain.timeline

import br.com.fpagency.fpedit.domain.model.Project
import java.util.ArrayDeque

class TimelineHistoryManager(
    private val maxHistorySize: Int = 100
) {
    private val _undoStack = ArrayDeque<TimelineCommand>()
    private val _redoStack = ArrayDeque<TimelineCommand>()

    val undoStack: List<TimelineCommand>
        get() = _undoStack.toList()

    val redoStack: List<TimelineCommand>
        get() = _redoStack.toList()

    fun canUndo(): Boolean = _undoStack.isNotEmpty()

    fun canRedo(): Boolean = _redoStack.isNotEmpty()

    fun pushAndExecute(command: TimelineCommand, project: Project): Project {
        val updatedProject = command.execute(project)
        _undoStack.push(command)
        if (_undoStack.size > maxHistorySize) {
            _undoStack.removeLast()
        }
        _redoStack.clear()
        return updatedProject
    }

    fun undo(project: Project): Project {
        if (!canUndo()) return project
        val command = _undoStack.pop()
        val updatedProject = command.undo(project)
        _redoStack.push(command)
        return updatedProject
    }

    fun redo(project: Project): Project {
        if (!canRedo()) return project
        val command = _redoStack.pop()
        val updatedProject = command.execute(project)
        _undoStack.push(command)
        return updatedProject
    }

    fun clear() {
        _undoStack.clear()
        _redoStack.clear()
    }
}
