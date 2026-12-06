package com.Lia.assistant.agent.social

import com.Lia.assistant.agent.core.ActionExpectation
import com.Lia.assistant.agent.core.ActionResult
import com.Lia.assistant.agent.core.Blocker
import com.Lia.assistant.agent.core.BlockerDetector
import com.Lia.assistant.agent.core.FailureReason
import com.Lia.assistant.agent.core.ScreenDriver
import com.Lia.assistant.agent.core.ScreenObservation
import com.Lia.assistant.agent.core.ScreenObserver
import com.Lia.assistant.agent.core.TargetResolver
import com.Lia.assistant.agent.core.TextInputExecutor
import com.Lia.assistant.agent.core.UiActionExecutor
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class SocialMediaTaskSession(
  val taskId: String,
  val request: SocialTaskRequest,
  private val driver: ScreenDriver,
  private val appOpener: (String) -> Boolean = { true },
) {
  val machine = TaskStateMachine()
  private val observer = ScreenObserver(driver)
  private val uiExecutor = UiActionExecutor(driver, observer)
  private val textExecutor = TextInputExecutor(driver, observer)
  private val steps = PlatformSelectors.buildPlan(request)

  private var stepIndex = 0
  private var lastBlocker: Blocker? = null
  private var statusMessage = "Initialized"
  private var status = TaskStatus.RUNNING

  fun start(): TaskReport {
    machine.moveTo(AgentState.OPENING_APP)
    if (!appOpener(request.platform.packageName)) {
      machine.moveTo(AgentState.FAILED)
      status = TaskStatus.FAILED
      statusMessage = "Could not open ${request.platform.name}"
      return report()
    }
    return runSteps()
  }

  fun control(command: ControlCommand, userExplicitlySaidYes: Boolean = false): TaskReport {
    when (command) {
      ControlCommand.STATUS -> return report()
      ControlCommand.CANCEL, ControlCommand.REJECT -> {
        if (!machine.current.isTerminal) {
          machine.moveTo(AgentState.CANCELLED)
        }
        status = TaskStatus.CANCELLED
        statusMessage = if (command == ControlCommand.REJECT) "Cancelled at user's request" else "Task cancelled"
        return report()
      }
      ControlCommand.CONFIRM -> {
        if (machine.current != AgentState.WAITING_FOR_CONFIRMATION) {
          return report().copy(message = "Refused: task is not awaiting confirmation (${machine.current})")
        }
        if (!userExplicitlySaidYes) {
          return report().copy(message = "Refused: explicit user confirmation ('yes') is required before publishing")
        }
        return executeConfirmedIrreversibleStep()
      }
      ControlCommand.RESUME -> {
        if (machine.current != AgentState.WAITING_FOR_USER) {
          return report().copy(message = "Task is not waiting for user intervention")
        }
        lastBlocker = null
        status = TaskStatus.RUNNING
        return runSteps()
      }
    }
  }

  private fun runSteps(): TaskReport {
    while (stepIndex < steps.size) {
      val step = steps[stepIndex]
      if (machine.current != AgentState.OBSERVING) {
        machine.moveTo(AgentState.OBSERVING)
      }

      val obs = observer.observe()
      if (obs == null) {
        machine.moveTo(AgentState.FAILED)
        status = TaskStatus.FAILED
        statusMessage = "Could not capture screen"
        return report()
      }

      val blocker = BlockerDetector.detect(obs)
      if (blocker != null) {
        lastBlocker = blocker
        machine.moveTo(AgentState.WAITING_FOR_USER)
        status = TaskStatus.WAITING_FOR_USER
        statusMessage = "Paused for user action: $blocker"
        return report()
      }

      val targetSpec = step.target
      if (targetSpec == null) {
        stepIndex++
        continue
      }

      machine.moveTo(AgentState.RESOLVING_TARGET)
      val element = TargetResolver.resolve(obs, targetSpec)
      if (element == null) {
        machine.moveTo(AgentState.RETRY)
        machine.moveTo(AgentState.REOBSERVE)
        val retryObs = observer.observe()
        val retryEl = retryObs?.let { TargetResolver.resolve(it, targetSpec) }
        if (retryEl == null) {
          machine.moveTo(AgentState.FAILED)
          status = TaskStatus.FAILED
          statusMessage = "Could not find UI target: ${step.label}"
          return report()
        }
        val retryOutcome = executeStepWithObservation(step, retryObs)
        if (retryOutcome != null) {
          return retryOutcome
        }
        continue
      }

      val outcomeReport = executeStepWithObservation(step, obs)
      if (outcomeReport != null) {
        return outcomeReport
      }
    }

    if (!machine.current.isTerminal) {
      machine.moveTo(AgentState.COMPLETED)
    }
    status = TaskStatus.COMPLETED
    statusMessage = if (request.mode == TaskMode.DRAFT) "Draft saved safely" else "Task completed"
    return report()
  }

  private fun executeStepWithObservation(step: PlanStep, obs: ScreenObservation): TaskReport? {
    machine.moveTo(AgentState.VALIDATING_TARGET)

    // PUBLISH mode pauses at WAITING_FOR_CONFIRMATION before any irreversible tap; DRAFT never publishes
    if (step.irreversible) {
      if (request.mode == TaskMode.DRAFT) {
        machine.moveTo(AgentState.FAILED)
        status = TaskStatus.FAILED
        statusMessage = "Blocked: DRAFT mode cannot execute irreversible publish step"
        return report()
      }
      machine.moveTo(AgentState.WAITING_FOR_CONFIRMATION)
      status = TaskStatus.WAITING_FOR_CONFIRMATION
      statusMessage = "Ready to ${step.label} on ${request.platform.name}. Ask user to confirm before continuing."
      return report()
    }

    return performStepExecution(step, obs)
  }

  private fun executeConfirmedIrreversibleStep(): TaskReport {
    val step = steps.getOrNull(stepIndex)
      ?: return report().copy(status = TaskStatus.FAILED, message = "No pending step")
    machine.moveTo(AgentState.OBSERVING)
    val obs = observer.observe()
    if (obs == null) {
      machine.moveTo(AgentState.FAILED)
      status = TaskStatus.FAILED
      statusMessage = "Could not re-observe screen before publish"
      return report()
    }
    machine.moveTo(AgentState.RESOLVING_TARGET)
    machine.moveTo(AgentState.VALIDATING_TARGET)
    machine.moveTo(AgentState.EXECUTING_ACTION)

    val spec = step.target!!
    val result = uiExecutor.tapTarget(
      obs = obs,
      spec = spec,
      expectation = ActionExpectation(targetGone = spec),
    )

    return when (result) {
      is ActionResult.Blocked -> {
        lastBlocker = result.blocker
        machine.moveTo(AgentState.WAITING_FOR_USER)
        status = TaskStatus.WAITING_FOR_USER
        statusMessage = "Paused by blocker during publish: ${result.blocker}"
        report()
      }
      is ActionResult.Failed -> {
        if (result.reason == FailureReason.VERIFICATION_FAILED) {
          machine.moveTo(AgentState.VERIFYING)
          machine.moveTo(AgentState.COMPLETED)
          status = TaskStatus.SUBMITTED_UNVERIFIED
          statusMessage = "Publish tap was performed, but completion could not be verified on screen (SUBMITTED_UNVERIFIED)."
          report()
        } else {
          machine.moveTo(AgentState.FAILED)
          status = TaskStatus.FAILED
          statusMessage = "Publish failed: ${result.reason}"
          report()
        }
      }
      is ActionResult.Success -> {
        machine.moveTo(AgentState.VERIFYING)
        val confirmed = result.observation?.let { after ->
          after.elements.any { el ->
            val t = el.text.lowercase()
            t.contains("shared") || t.contains("posted") || t.contains("done") || TargetResolver.resolve(after, spec) == null
          }
        } ?: false

        machine.moveTo(AgentState.COMPLETED)
        if (confirmed) {
          status = TaskStatus.COMPLETED
          statusMessage = "Published and verified on ${request.platform.name}."
        } else {
          status = TaskStatus.SUBMITTED_UNVERIFIED
          statusMessage = "Submitted, but post confirmation could not be verified (SUBMITTED_UNVERIFIED)."
        }
        report()
      }
    }
  }

  private fun performStepExecution(step: PlanStep, obs: ScreenObservation): TaskReport? {
    machine.moveTo(AgentState.EXECUTING_ACTION)
    val spec = step.target!!
    val result = if (step.textInput != null) {
      textExecutor.enterText(obs, spec, step.textInput)
    } else {
      uiExecutor.tapTarget(obs, spec)
    }

    return when (result) {
      is ActionResult.Blocked -> {
        lastBlocker = result.blocker
        machine.moveTo(AgentState.WAITING_FOR_USER)
        status = TaskStatus.WAITING_FOR_USER
        statusMessage = "Paused for user action: ${result.blocker}"
        report()
      }
      is ActionResult.Failed -> {
        machine.moveTo(AgentState.FAILED)
        status = TaskStatus.FAILED
        statusMessage = "Step '${step.label}' failed: ${result.reason} (${result.detail})"
        report()
      }
      is ActionResult.Success -> {
        machine.moveTo(AgentState.VERIFYING)
        stepIndex++
        if (stepIndex < steps.size) {
          machine.moveTo(AgentState.NEXT_STEP)
          null
        } else {
          machine.moveTo(AgentState.COMPLETED)
          status = TaskStatus.COMPLETED
          statusMessage = if (request.mode == TaskMode.DRAFT) "Draft saved on ${request.platform.name}." else "Completed."
          report()
        }
      }
    }
  }

  private fun report() = TaskReport(
    taskId = taskId,
    status = status,
    state = machine.current,
    message = statusMessage,
    blocker = lastBlocker,
    history = machine.history,
  )
}

object SocialMediaAgent {
  private val tasks = ConcurrentHashMap<String, SocialMediaTaskSession>()

  fun startTask(
    request: SocialTaskRequest,
    driver: ScreenDriver,
    appOpener: (String) -> Boolean,
  ): TaskReport {
    val taskId = "social_${UUID.randomUUID().toString().take(8)}"
    val session = SocialMediaTaskSession(taskId, request, driver, appOpener)
    tasks[taskId] = session
    return session.start()
  }

  fun controlTask(
    taskId: String,
    command: ControlCommand,
    userExplicitlySaidYes: Boolean = false,
  ): TaskReport? {
    val session = tasks[taskId] ?: return null
    return session.control(command, userExplicitlySaidYes)
  }
}
