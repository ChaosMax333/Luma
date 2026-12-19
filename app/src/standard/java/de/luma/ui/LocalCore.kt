package de.luma.ui

import androidx.compose.runtime.Composable
import de.luma.studio.GrammarCheckProvider

@Suppress("UNUSED_PARAMETER")
@Composable internal fun rememberLocalCore(language: String, manage: Boolean): GrammarCheckProvider? = null

@Suppress("UNUSED_PARAMETER")
@Composable internal fun WithLocalCore(s: LearningState, content: @Composable () -> Unit) = content()

@Suppress("UNUSED_PARAMETER")
@Composable internal fun AnswerHint(language: String, text: String, word: Boolean = false) {}
