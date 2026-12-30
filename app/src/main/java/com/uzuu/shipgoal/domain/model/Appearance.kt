package com.uzuu.shipgoal.domain.model

data class Appearance(
    val theme: String = "original",
    val mode: String = "system",
    val accent: String = "",
    val income: String = "auto",
    val simpleArt: Boolean = false,
    val logo: String = "bolt",
    val photo: String = "",
    val crop: Boolean = false
)
