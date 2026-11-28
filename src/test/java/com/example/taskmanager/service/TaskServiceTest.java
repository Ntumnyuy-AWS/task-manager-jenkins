package com.example.taskmanager.service;

import com.example.taskmanager.dto.CreateTaskRequest;
import com.example.taskmanager.dto.UpdateTaskRequest;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {
    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private TaskService taskService;

    @Test
    void createsTask() {
        CreateTaskRequest request = new CreateTaskRequest("Learn Jenkins", "Build a pipeline");
        Task saved = new Task(request.title(), request.description());
        when(taskRepository.save(any(Task.class))).thenReturn(saved);

        Task result = taskService.createTask(request);

        assertEquals("Learn Jenkins", result.getTitle());
        assertEquals(TaskStatus.PENDING, result.getStatus());
        verify(taskRepository).save(any(Task.class));
    }

    @Test
    void retrievesAllTasks() {
        when(taskRepository.findAll()).thenReturn(List.of(new Task("One", "First")));
        assertEquals(1, taskService.getAllTasks().size());
        verify(taskRepository).findAll();
    }

    @Test
    void retrievesTaskById() {
        Task task = new Task("One", "First");
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        assertEquals("One", taskService.getTaskById(1L).getTitle());
    }

    @Test
    void updatesTask() {
        Task task = new Task("Old title", "Old description");
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);

        Task result = taskService.updateTask(1L, new UpdateTaskRequest("New title", "New description"));

        assertEquals("New title", result.getTitle());
        assertEquals("New description", result.getDescription());
    }

    @Test
    void deletesTask() {
        Task task = new Task("Delete me", "Description");
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));

        taskService.deleteTask(1L);

        verify(taskRepository).delete(task);
    }

    @Test
    void throwsWhenTaskDoesNotExist() {
        when(taskRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> taskService.getTaskById(404L));
    }
}
