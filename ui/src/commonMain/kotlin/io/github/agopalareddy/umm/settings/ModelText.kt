package io.github.agopalareddy.umm.settings

import io.github.agopalareddy.umm.core.openrouter.ModelInfo

// OpenRouter names models "Company: Model".

fun ModelInfo.company(): String = if (": " in name) name.substringBefore(": ") else id.substringBefore('/')

fun ModelInfo.shortName(): String = name.substringAfter(": ")

/** The model with this [id], or a stand-in named after the id when the live lists don't have it. */
fun modelNamed(id: String, models: List<ModelInfo>): ModelInfo =
    models.firstOrNull { it.id == id } ?: ModelInfo(id, id.substringAfter('/'), 0, null, null)

/** The company names with the most models, for the filter chips. */
fun topCompanies(models: List<ModelInfo>, count: Int): List<String> =
    models.groupingBy { it.company() }.eachCount().entries.sortedByDescending { it.value }.take(count).map { it.key }

/**
 * A readable price, or null when it isn't clear. OpenRouter prices speech models either per token or, with no output
 * price, per second of audio. A few are per hour with nothing to say so; those come out absurdly high, so skip them.
 */
fun ModelInfo.price(speech: Boolean): String? {
    val input = promptPrice?.toDoubleOrNull()?.takeIf { it >= 0 } ?: return null
    val output = completionPrice?.toDoubleOrNull()?.takeIf { it >= 0 } ?: return null
    return when {
        input == 0.0 && output == 0.0 -> "Free"
        speech && output == 0.0 -> (input * 60).takeIf { it < 1 }?.let { "${usd(it)} per minute" }
        else -> "${usd(input * 1_000_000)} in, ${usd(output * 1_000_000)} out per 1M tokens"
    }
}
