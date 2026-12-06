package com.Lia.assistant

import com.Lia.assistant.agent.core.ActionResult
import com.Lia.assistant.agent.core.Blocker
import com.Lia.assistant.agent.core.CapturedScreen
import com.Lia.assistant.agent.core.DriverOutcome
import com.Lia.assistant.agent.core.DriverStatus
import com.Lia.assistant.agent.core.FailureReason
import com.Lia.assistant.agent.core.ScreenDriver
import com.Lia.assistant.agent.core.ScreenObservation
import com.Lia.assistant.agent.core.ScreenObserver
import com.Lia.assistant.agent.core.ScrollDirection
import com.Lia.assistant.agent.core.TargetSpec
import com.Lia.assistant.agent.core.UiActionExecutor
import com.Lia.assistant.agent.core.UiBounds
import com.Lia.assistant.agent.core.UiElement
import com.Lia.assistant.agent.social.AgentState
import com.Lia.assistant.agent.social.ControlCommand
import com.Lia.assistant.agent.social.Platform
import com.Lia.assistant.agent.social.SocialAction
import com.Lia.assistant.agent.social.SocialMediaAgent
import com.Lia.assistant.agent.social.SocialTaskRequest
import com.Lia.assistant.agent.social.TaskMode
import com.Lia.assistant.agent.social.TaskStateMachine
import com.Lia.assistant.agent.social.TaskStatus
import com.Lia.assistant.agent.whatsapp.WhatsAppContactLookup
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeScreenDriver(
  private val screens: MutableList<CapturedScreen>,
  private val onClick: ((UiElement) -> Unit)? = null,
) : ScreenDriver {
  var index = 0

  override fun capture(): CapturedScreen? = screens.getOrNull(index.coerceAtMost(screens.lastIndex))

  override fun clickElement(obs: ScreenObservation, element: UiElement): DriverOutcome {
    onClick?.invoke(element)
    if (index < screens.lastIndex) index++
    return DriverOutcome(DriverStatus.OK)
  }

  override fun gestureTap(x: Float, y: Float): DriverOutcome = DriverOutcome(DriverStatus.OK)

  override fun setText(obs: ScreenObservation, element: UiElement?, text: String): DriverOutcome {
    if (index < screens.lastIndex) index++
    return DriverOutcome(DriverStatus.OK)
  }

  override fun scroll(direction: ScrollDirection): DriverOutcome = DriverOutcome(DriverStatus.OK)
  override fun back(): DriverOutcome = DriverOutcome(DriverStatus.OK)
  override fun home(): DriverOutcome = DriverOutcome(DriverStatus.OK)
}

private fun makeScreen(pkg: String, vararg els: UiElement) = CapturedScreen(
  packageName = pkg,
  windowClass = "Main",
  elements = els.toList(),
  screenWidth = 1080,
  screenHeight = 2400,
  windowStamp = 1L,
)

class DirectVisualAgentTest {
  @Test
  fun stateMachineEnforcesLegalTransitionsAndTerminalStates() {
    val sm = TaskStateMachine()
    sm.moveTo(AgentState.OPENING_APP)
    sm.moveTo(AgentState.OBSERVING)
    sm.moveTo(AgentState.RESOLVING_TARGET)
    sm.moveTo(AgentState.VALIDATING_TARGET)
    sm.moveTo(AgentState.WAITING_FOR_CONFIRMATION)
    sm.moveTo(AgentState.EXECUTING_ACTION)
    sm.moveTo(AgentState.VERIFYING)
    sm.moveTo(AgentState.COMPLETED)

    val illegal = runCatching { sm.moveTo(AgentState.OBSERVING) }
    assertTrue(illegal.isFailure)

    val fresh = TaskStateMachine()
    val jump = runCatching { fresh.moveTo(AgentState.EXECUTING_ACTION) }
    assertTrue(jump.isFailure)
  }

  @Test
  fun instagramPublishPausesForConfirmationRequiresYesAndVerifies() {
    val pkg = Platform.INSTAGRAM.packageName
    val driver = FakeScreenDriver(
      mutableListOf(
        makeScreen(pkg, UiElement("1", text = "Create post", clickable = true, bounds = UiBounds(0, 0, 100, 100))),
        makeScreen(pkg, UiElement("2", text = "Next", clickable = true, bounds = UiBounds(0, 0, 100, 100))),
        makeScreen(
          pkg,
          UiElement("3", text = "Write a caption", editable = true, bounds = UiBounds(0, 0, 100, 100)),
          UiElement("5", text = "Share", clickable = true, bounds = UiBounds(0, 120, 100, 200)),
        ),
        makeScreen(
          pkg,
          UiElement("4", text = "Hello coffee!", editable = true, bounds = UiBounds(0, 0, 100, 100)),
          UiElement("5", text = "Share", clickable = true, bounds = UiBounds(0, 120, 100, 200)),
        ),
        makeScreen(pkg, UiElement("6", text = "Shared to feed", clickable = false)),
      ),
    )

    val req = SocialTaskRequest(
      platform = Platform.INSTAGRAM,
      action = SocialAction.CREATE_POST,
      mediaUri = "content://media/external/images/media/42",
      caption = "Hello coffee!",
      mode = TaskMode.PUBLISH,
      targetAccount = null,
    )

    val initial = SocialMediaAgent.startTask(req, driver) { true }
    assertEquals(TaskStatus.WAITING_FOR_CONFIRMATION, initial.status)
    assertEquals(AgentState.WAITING_FOR_CONFIRMATION, initial.state)

    // Without explicit yes, CONFIRM is refused
    val refused = SocialMediaAgent.controlTask(initial.taskId, ControlCommand.CONFIRM, userExplicitlySaidYes = false)!!
    assertEquals(TaskStatus.WAITING_FOR_CONFIRMATION, refused.status)

    // With explicit yes, Share executes and verifies
    val confirmed = SocialMediaAgent.controlTask(initial.taskId, ControlCommand.CONFIRM, userExplicitlySaidYes = true)!!
    assertEquals(TaskStatus.COMPLETED, confirmed.status)
  }

  @Test
  fun publishWithoutConfirmationMarkersReturnsSubmittedUnverified() {
    val pkg = Platform.FACEBOOK.packageName
    val driver = FakeScreenDriver(
      mutableListOf(
        makeScreen(pkg, UiElement("1", text = "What's on your mind?", clickable = true)),
        makeScreen(
          pkg,
          UiElement("2", text = "Write", editable = true),
          UiElement("4", text = "Post", clickable = true),
        ),
        makeScreen(
          pkg,
          UiElement("3", text = "Morning brew", editable = true),
          UiElement("4", text = "Post", clickable = true),
        ),
        // Post remains visible after tap so targetGone verification cannot confirm -> SUBMITTED_UNVERIFIED
        makeScreen(pkg, UiElement("4", text = "Post", clickable = true)),
      ),
    )

    val req = SocialTaskRequest(
      platform = Platform.FACEBOOK,
      action = SocialAction.TEXT_POST,
      mediaUri = null,
      caption = "Morning brew",
      mode = TaskMode.PUBLISH,
      targetAccount = null,
    )
    val waiting = SocialMediaAgent.startTask(req, driver) { true }
    assertEquals(TaskStatus.WAITING_FOR_CONFIRMATION, waiting.status)

    val done = SocialMediaAgent.controlTask(waiting.taskId, ControlCommand.CONFIRM, userExplicitlySaidYes = true)!!
    assertEquals(TaskStatus.SUBMITTED_UNVERIFIED, done.status)
  }

  @Test
  fun blockerPausesAndResumeContinues() {
    val pkg = Platform.FACEBOOK.packageName
    val driver = FakeScreenDriver(
      mutableListOf(
        makeScreen(pkg, UiElement("1", text = "Please complete CAPTCHA")),
        makeScreen(pkg, UiElement("2", text = "What's on your mind?", clickable = true)),
        makeScreen(
          pkg,
          UiElement("3", text = "Draft", editable = true),
          UiElement("5", text = "Save as draft", clickable = true),
        ),
        makeScreen(
          pkg,
          UiElement("4", text = "Hi", editable = true),
          UiElement("5", text = "Save as draft", clickable = true),
        ),
        makeScreen(pkg, UiElement("6", text = "Saved")),
      ),
    )
    val req = SocialTaskRequest(
      platform = Platform.FACEBOOK,
      action = SocialAction.TEXT_POST,
      mediaUri = null,
      caption = "Hi",
      mode = TaskMode.DRAFT,
      targetAccount = null,
    )
    val paused = SocialMediaAgent.startTask(req, driver) { true }
    assertEquals(TaskStatus.WAITING_FOR_USER, paused.status)
    assertEquals(Blocker.CAPTCHA, paused.blocker)

    // User clears CAPTCHA on device -> move screen index forward and resume
    driver.index = 1
    val resumed = SocialMediaAgent.controlTask(paused.taskId, ControlCommand.RESUME)!!
    assertEquals(TaskStatus.COMPLETED, resumed.status)
  }

  @Test
  fun staleObservationIsRejected() {
    val driver = FakeScreenDriver(
      mutableListOf(makeScreen("com.test", UiElement("1", text = "OK", clickable = true))),
    )
    val observer = ScreenObserver(driver)
    val staleObs = observer.observe()!!
    val freshObs = observer.observe()!!
    assertTrue(observer.isFresh(freshObs))

    val exec = UiActionExecutor(driver, observer)
    val res = exec.tapTarget(staleObs, TargetSpec(textEquals = "OK"))
    assertTrue(res is ActionResult.Failed && res.reason == FailureReason.STALE_OBSERVATION)
  }

  @Test
  fun socialTaskRequestRejectsInvalidPayloads() {
    val badUri = JSONObject()
      .put("platform", "INSTAGRAM")
      .put("action", "CREATE_POST")
      .put("mode", "DRAFT")
      .put("media_uri", "https://example.com/photo.jpg")
    assertTrue(SocialTaskRequest.parse(badUri) is SocialTaskRequest.Companion.ParseResult.Invalid)

    val badTextPost = JSONObject()
      .put("platform", "INSTAGRAM")
      .put("action", "TEXT_POST")
      .put("mode", "DRAFT")
      .put("caption", "Hello")
    assertTrue(SocialTaskRequest.parse(badTextPost) is SocialTaskRequest.Companion.ParseResult.Invalid)
  }

  @Test
  fun whatsappAmbiguityDetectsMultipleDistinctContacts() {
    val res = WhatsAppContactLookup.checkAmbiguity(
      "Rahul",
      listOf("Rahul Sharma" to "+919800000001", "Rahul Verma" to "+919800000002"),
    )
    assertTrue(res is WhatsAppContactLookup.LookupResult.Ambiguous)
  }
}
