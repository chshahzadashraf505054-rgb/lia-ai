package com.Lia.assistant.agent.social

import com.Lia.assistant.agent.core.TargetSpec

object PlatformSelectors {
  fun buildPlan(request: SocialTaskRequest): List<PlanStep> {
    return when (request.platform) {
      Platform.INSTAGRAM -> buildInstagramPlan(request)
      Platform.FACEBOOK -> buildFacebookPlan(request)
    }
  }

  private fun buildInstagramPlan(req: SocialTaskRequest): List<PlanStep> {
    val steps = mutableListOf<PlanStep>()
    steps += PlanStep(
      id = "open_create",
      label = "Open Create",
      target = TargetSpec(textContains = "Create", clickableOnly = true),
    )
    if (req.action == SocialAction.CREATE_REEL) {
      steps += PlanStep(
        id = "select_reel",
        label = "Select Reel",
        target = TargetSpec(textEquals = "Reel"),
      )
    } else if (req.action == SocialAction.CREATE_STORY) {
      steps += PlanStep(
        id = "select_story",
        label = "Select Story",
        target = TargetSpec(textEquals = "Story"),
      )
    }
    steps += PlanStep(
      id = "next_step",
      label = "Next",
      target = TargetSpec(textEquals = "Next"),
    )
    if (req.caption.isNotBlank() && req.action != SocialAction.CREATE_STORY) {
      steps += PlanStep(
        id = "enter_caption",
        label = "Write caption",
        target = TargetSpec(textContains = "caption", editableOnly = true),
        textInput = req.caption,
      )
    }
    if (req.mode == TaskMode.DRAFT) {
      steps += PlanStep(
        id = "save_draft",
        label = "Save draft",
        target = TargetSpec(textContains = "Save draft"),
        irreversible = false,
      )
    } else {
      steps += PlanStep(
        id = "publish_share",
        label = "Share",
        target = TargetSpec(textEquals = "Share"),
        irreversible = true,
      )
    }
    return steps
  }

  private fun buildFacebookPlan(req: SocialTaskRequest): List<PlanStep> {
    val steps = mutableListOf<PlanStep>()
    steps += PlanStep(
      id = "open_composer",
      label = "Open composer",
      target = TargetSpec(textContains = "What's on your mind"),
    )
    if (req.caption.isNotBlank()) {
      steps += PlanStep(
        id = "enter_text",
        label = "Write post text",
        target = TargetSpec(editableOnly = true),
        textInput = req.caption,
      )
    }
    if (req.mode == TaskMode.DRAFT) {
      steps += PlanStep(
        id = "save_draft",
        label = "Save as draft",
        target = TargetSpec(textContains = "Save as draft"),
        irreversible = false,
      )
    } else {
      steps += PlanStep(
        id = "publish_post",
        label = "Post",
        target = TargetSpec(textEquals = "Post"),
        irreversible = true,
      )
    }
    return steps
  }
}
