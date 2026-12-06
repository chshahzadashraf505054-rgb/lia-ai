package com.Lia.assistant.agent.social

enum class AgentState(val isTerminal: Boolean = false) {
  IDLE,
  OPENING_APP,
  OBSERVING,
  RESOLVING_TARGET,
  VALIDATING_TARGET,
  EXECUTING_ACTION,
  WAITING_FOR_UI,
  VERIFYING,
  NEXT_STEP,
  RETRY,
  REOBSERVE,
  WAITING_FOR_CONFIRMATION,
  WAITING_FOR_USER,
  COMPLETED(isTerminal = true),
  FAILED(isTerminal = true),
  CANCELLED(isTerminal = true),
}

class TaskStateMachine {
  private val _history = mutableListOf(AgentState.IDLE)
  val history: List<AgentState> get() = _history.toList()

  var current: AgentState = AgentState.IDLE
    private set

  fun moveTo(next: AgentState) {
    if (current.isTerminal) {
      throw IllegalStateException("Cannot transition out of terminal state $current -> $next")
    }
    if (next == AgentState.FAILED || next == AgentState.CANCELLED) {
      current = next
      _history.add(next)
      return
    }
    val allowed = ALLOWED_TRANSITIONS[current].orEmpty()
    if (next !in allowed) {
      throw IllegalStateException("Illegal transition: $current -> $next")
    }
    current = next
    _history.add(next)
  }

  companion object {
    val ALLOWED_TRANSITIONS: Map<AgentState, Set<AgentState>> = mapOf(
      AgentState.IDLE to setOf(AgentState.OPENING_APP, AgentState.OBSERVING),
      AgentState.OPENING_APP to setOf(AgentState.OBSERVING, AgentState.WAITING_FOR_UI, AgentState.WAITING_FOR_USER),
      AgentState.OBSERVING to setOf(AgentState.RESOLVING_TARGET, AgentState.WAITING_FOR_USER, AgentState.REOBSERVE, AgentState.COMPLETED),
      AgentState.RESOLVING_TARGET to setOf(AgentState.VALIDATING_TARGET, AgentState.RETRY, AgentState.REOBSERVE, AgentState.WAITING_FOR_USER),
      AgentState.VALIDATING_TARGET to setOf(AgentState.EXECUTING_ACTION, AgentState.WAITING_FOR_CONFIRMATION, AgentState.WAITING_FOR_USER, AgentState.REOBSERVE),
      AgentState.EXECUTING_ACTION to setOf(AgentState.WAITING_FOR_UI, AgentState.VERIFYING, AgentState.RETRY, AgentState.WAITING_FOR_USER),
      AgentState.WAITING_FOR_UI to setOf(AgentState.VERIFYING, AgentState.OBSERVING, AgentState.REOBSERVE, AgentState.WAITING_FOR_USER),
      AgentState.VERIFYING to setOf(AgentState.NEXT_STEP, AgentState.COMPLETED, AgentState.RETRY, AgentState.REOBSERVE, AgentState.WAITING_FOR_USER),
      AgentState.NEXT_STEP to setOf(AgentState.OBSERVING, AgentState.RESOLVING_TARGET, AgentState.COMPLETED),
      AgentState.RETRY to setOf(AgentState.OBSERVING, AgentState.REOBSERVE, AgentState.RESOLVING_TARGET, AgentState.EXECUTING_ACTION),
      AgentState.REOBSERVE to setOf(AgentState.OBSERVING, AgentState.RESOLVING_TARGET, AgentState.WAITING_FOR_USER),
      AgentState.WAITING_FOR_CONFIRMATION to setOf(AgentState.EXECUTING_ACTION, AgentState.OBSERVING),
      AgentState.WAITING_FOR_USER to setOf(AgentState.OBSERVING, AgentState.REOBSERVE, AgentState.RESOLVING_TARGET),
    )
  }
}
