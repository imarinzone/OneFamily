package com.ritesh.parser.core.rules

import com.ritesh.parser.core.ParsedTransaction

/**
 * Sample SMS payload associated with an [AdditionalTransactionRule], surfaced automatically
 * inside the in-app Test SMS Parse dialog so each rule can be verified in one tap.
 */
data class AdditionalRuleSample(
    val label: String,
    val sender: String,
    val body: String
)

/**
 * Successful match result returned by [AdditionalTransactionRulesRegistry.tryParse].
 */
data class AdditionalRuleMatch(
    val rule: AdditionalTransactionRule,
    val transaction: ParsedTransaction
)

/**
 * Contract for modular, pluggable additional SMS transaction rules living in
 * `com.ritesh.parser.core.rules`.
 *
 * Add new bank/mandate/card/UPI SMS formats by implementing this interface in its own file
 * under `com.ritesh.parser.core.rules` and registering it in [AdditionalTransactionRulesRegistry].
 */
interface AdditionalTransactionRule {

    /** Stable identifier for diagnostics & debugging (e.g., `"autopay_emandate_success"`). */
    val ruleId: String

    /** Human-readable name shown in Test SMS Parse diagnostics. */
    val displayName: String

    /** Optional built-in example SMS exposed in Test SMS Parse. */
    val sample: AdditionalRuleSample?
        get() = null

    /**
     * Fast body-level check indicating that this rule recognizes the SMS as a completed
     * transaction. When `true`, generic soft filters (such as mandate/statement notices)
     * will not reject the SMS prematurely.
     */
    fun matchesBody(smsBody: String): Boolean

    /**
     * Optional sender-aware match predicate (defaults to [matchesBody]).
     */
    fun matches(smsBody: String, normalizedSender: String): Boolean = matchesBody(smsBody)

    /**
     * Parses a matching SMS into a [ParsedTransaction], or returns `null` to allow standard
     * bank parsers to handle it.
     */
    fun parse(
        smsBody: String,
        sender: String,
        normalizedSender: String,
        timestamp: Long
    ): ParsedTransaction?
}
