package com.example.model

/**
 * The outcome of one finished match, as far as the sources report it.
 *
 * UNKNOWN means no winner was reported. It is not a loss: a source that says
 * nothing has not said the team lost, and a form strip that renders silence as
 * a loss is stating a result nobody reported. DRAW exists because a reported
 * level score is a real outcome and is different again from silence.
 */
enum class FormResult { WIN, DRAW, LOSS, UNKNOWN }
