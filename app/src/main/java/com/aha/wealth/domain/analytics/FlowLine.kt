package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.PortfolioFlow

/** A [PortfolioFlow] with the names S-203 writes; [otherName] is the asset on the other side of a transfer. */
data class FlowLine(
    val flow: PortfolioFlow,
    val assetName: String,
    val otherName: String?,
)
