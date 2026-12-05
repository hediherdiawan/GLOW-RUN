package com.example.game.input

/**
 * Converts directions as seen by the player on the phone screen into game actions.
 *
 * The runner camera looks toward +Z. With Android/OpenGL's current view matrix,
 * positive world X projects to screen-left, so the horizontal lane deltas are
 * intentionally opposite to the world-X sign.
 */
enum class ScreenHorizontalDirection { LEFT, RIGHT }
enum class ScreenVerticalDirection { UP, DOWN }
enum class RunnerVerticalAction { JUMP, SLIDE }

object RunnerInputMapper {
    fun laneDelta(direction: ScreenHorizontalDirection): Int = when (direction) {
        ScreenHorizontalDirection.LEFT -> +1
        ScreenHorizontalDirection.RIGHT -> -1
    }

    fun verticalAction(direction: ScreenVerticalDirection): RunnerVerticalAction = when (direction) {
        ScreenVerticalDirection.UP -> RunnerVerticalAction.JUMP
        ScreenVerticalDirection.DOWN -> RunnerVerticalAction.SLIDE
    }
}
