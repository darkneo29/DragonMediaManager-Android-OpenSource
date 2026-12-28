package com.example.mediamanager.tasker.helper

import com.example.mediamanager.tasker.model.TaskerActionInput
import com.example.mediamanager.tasker.model.TaskerActionOutput
import com.example.mediamanager.tasker.runner.TaskerActionRunner
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfig
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfigHelper
import com.joaomgcd.taskerpluginlibrary.input.TaskerInput

/**
 * Helper class that connects the Tasker plugin configuration with the runner.
 * This class is used by both the configuration activity and the receiver.
 */
class TaskerActionHelper(config: TaskerPluginConfig<TaskerActionInput>) :
    TaskerPluginConfigHelper<TaskerActionInput, TaskerActionOutput, TaskerActionRunner>(config) {

    override val runnerClass: Class<TaskerActionRunner>
        get() = TaskerActionRunner::class.java

    override val inputClass: Class<TaskerActionInput>
        get() = TaskerActionInput::class.java

    override val outputClass: Class<TaskerActionOutput>
        get() = TaskerActionOutput::class.java
}
