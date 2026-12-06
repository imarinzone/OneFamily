package com.ritesh.parser.core.bank

import java.math.BigDecimal

/**
 * HDFC Bank Parser (`HDFCBK`, `HDFCBN`, `HDFCCB`)
 * Supports HDFC multi-line UPI alerts ("Sent Rs.X From HDFC Bank A/C *1234 To Merchant"),
 * Account debits/credits, and HDFC Credit Card transactions.
 */
class HDFCBankParser : BankParser() {
    override val bankName: String = "HDFC Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("HDFC") || normalized in setOf("HDFCBK", "HDFCBN", "HDFCCB", "HDFCLN")
    }

    override fun extractMerchant(message: String, sender: String): String? {
        val sanitized = stripTrailingDisclaimers(message)
        if (sanitized.isBlank()) return null

        // HDFC multiline format: "Sent Rs.450.00\nFrom HDFC Bank A/C *4821\nTo Zomato Limited\nOn 05/11"
        val multilineTo = Regex(
            """(?:(?m)^\s*To|\bFrom\s+[^\n\r]+?\s+To)\s+([^\n\r]+?)(?:\r?\n|\s+On\b|\s+Ref\b|\.\s|\.$|$)""",
            RegexOption.IGNORE_CASE
        )
        for (match in multilineTo.findAll(sanitized)) {
            val cleaned = cleanMerchantName(match.groupValues[1])
            if (isValidMerchantName(cleaned)) return cleaned
        }

        // HDFC Card / RuPay UPI multiline format:
        // "Txn Rs.300.00\nOn HDFC Bank Card 5589\nAt *ky8k@pty \nby UPI 042364139744\nOn 06-12"
        val multilineAt = Regex(
            """(?m)^\s*At\s+([^\n\r]+?)(?:\r?\n|\s+by\s+UPI\b|\s+On\b|\s+Ref\b|$)""",
            RegexOption.IGNORE_CASE
        )
        for (match in multilineAt.findAll(sanitized)) {
            val cleaned = cleanMerchantName(match.groupValues[1])
            if (isValidMerchantName(cleaned)) return cleaned
        }

        // HDFC Card format: "Rs 1,299.00 spent on HDFC Bank Card x4821 at AMAZON INDIA on..."
        val cardAt = Regex("""\bat\s+([A-Za-z0-9*._\-@\s&']+?)\s+(?:by\s+upi\b|on\s+[0-9]{1,2})""", RegexOption.IGNORE_CASE)
        for (match in cardAt.findAll(sanitized)) {
            val cleaned = cleanMerchantName(match.groupValues[1])
            if (isValidMerchantName(cleaned)) return cleaned
        }

        return super.extractMerchant(sanitized, sender)
    }
}

/**
 * State Bank of India Parser (`SBIINB`, `SBIPSG`, `SBICRD`, `ATMSBI`, `CBSSBI`)
 * Supports SBI YONO/UPI ("Dear UPI user A/C X1234 debited by 350.0 on date... trf to Merchant Refno...")
 * and SBI Card alerts.
 */
class SBIBankParser : BankParser() {
    override val bankName: String = "State Bank of India"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("SBI") || normalized in setOf("SBIINB", "SBIPSG", "SBICRD", "ATMSBI", "CBSSBI", "SBIUPI")
    }

    override fun extractAmount(message: String): BigDecimal? {
        // SBI often omits Rs. in UPI SMS: "A/C X9102 debited by 480.00 on date"
        val sbiDebitedBy = Regex("""(?:debited|credited)\s+by\s+(?:Rs\.?|INR|₹)?\s*([0-9,]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        sbiDebitedBy.find(message)?.let {
            val amount = it.groupValues[1].replace(",", "").toBigDecimalOrNull()
            if (amount != null && amount > BigDecimal.ZERO) return amount
        }
        return super.extractAmount(message)
    }

    override fun extractMerchant(message: String, sender: String): String? {
        val sanitized = stripTrailingDisclaimers(message)
        // SBI "trf to Swiggy Refno 431012345678"
        val trfTo = Regex("""\btrf\s+to\s+([A-Za-z0-9\s&._'\-]+?)(?:\s+Ref(?:\s*No)?|\s+on\b|\.|$)""", RegexOption.IGNORE_CASE)
        for (match in trfTo.findAll(sanitized)) {
            val cleaned = cleanMerchantName(match.groupValues[1])
            if (isValidMerchantName(cleaned)) return cleaned
        }
        return super.extractMerchant(sanitized, sender)
    }
}

/**
 * ICICI Bank Parser (`ICICIB`, `ICICIT`, `ICICIC`)
 * Supports ICICI Acct XX123 debited for Rs X; <Merchant> credited.
 */
class ICICIBankParser : BankParser() {
    override val bankName: String = "ICICI Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("ICICI") || normalized in setOf("ICICIB", "ICICIT", "ICICIC")
    }

    override fun extractMerchant(message: String, sender: String): String? {
        val sanitized = stripTrailingDisclaimers(message)
        // ICICI format: "ICICI Bank Acct XX819 debited for Rs 620.00 on 05-Nov-26; BIGBASKET credited. UPI:..."
        val semiCredited = Regex(""";\s*([A-Za-z0-9\s&._'\-@]+?)\s+credited""", RegexOption.IGNORE_CASE)
        for (match in semiCredited.findAll(sanitized)) {
            val cleaned = cleanMerchantName(match.groupValues[1])
            if (isValidMerchantName(cleaned)) return cleaned
        }
        return super.extractMerchant(sanitized, sender)
    }
}

/**
 * Axis Bank Parser (`AXISBK`, `AXISMR`, `AXISCC`)
 */
class AxisBankParser : BankParser() {
    override val bankName: String = "Axis Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("AXIS") || normalized in setOf("AXISBK", "AXISMR", "AXISCC")
    }

    override fun extractMerchant(message: String, sender: String): String? {
        val sanitized = stripTrailingDisclaimers(message)
        // Axis UPI format: "UPI/P2M/431098765432/STARBUCKS COFFEE"
        val axisUpi = Regex("""UPI/(?:P2[AM]/)?[0-9]+/([^\n\r./]+)""", RegexOption.IGNORE_CASE)
        for (match in axisUpi.findAll(sanitized)) {
            val cleaned = cleanMerchantName(match.groupValues[1])
            if (isValidMerchantName(cleaned)) return cleaned
        }
        return super.extractMerchant(sanitized, sender)
    }
}

/**
 * Kotak Mahindra Bank Parser (`KOTAKB`, `KOTAKM`, `KOTAKC`)
 */
class KotakBankParser : BankParser() {
    override val bankName: String = "Kotak Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("KOTAK") || normalized in setOf("KOTAKB", "KOTAKM", "KOTAKC")
    }
}

/**
 * IDFC First Bank Parser (`IDFCFB`, `IDFCBK`)
 */
class IDFCFirstBankParser : BankParser() {
    override val bankName: String = "IDFC First Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("IDFC") || normalized in setOf("IDFCFB", "IDFCBK")
    }
}

/**
 * IndusInd Bank Parser (`INDUSB`, `INDUSL`)
 */
class IndusIndBankParser : BankParser() {
    override val bankName: String = "IndusInd Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("INDUS") || normalized in setOf("INDUSB", "INDUSL")
    }
}

/**
 * Yes Bank Parser (`YESBNK`, `YESBCC`)
 */
class YesBankParser : BankParser() {
    override val bankName: String = "Yes Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("YESB") || normalized in setOf("YESBNK", "YESBCC")
    }
}

/**
 * Punjab National Bank Parser (`PNBSMS`, `PNBCRD`)
 */
class PNBBankParser : BankParser() {
    override val bankName: String = "Punjab National Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("PNB") || normalized in setOf("PNBSMS", "PNBCRD")
    }
}

/**
 * Bank of Baroda Parser (`BARODA`, `BOBTXN`, `BOBSMS`)
 */
class BankOfBarodaParser : BankParser() {
    override val bankName: String = "Bank of Baroda"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("BOB") || normalized.contains("BARODA") || normalized in setOf("BARODA", "BOBTXN", "BOBSMS")
    }
}

/**
 * Federal Bank Parser (`FEDBNK`, `FEDFIB`)
 */
class FederalBankParser : BankParser() {
    override val bankName: String = "Federal Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("FEDBNK") || normalized.contains("FEDERAL") || normalized == "FEDFIB"
    }
}

/**
 * Canara Bank Parser (`CANBNK`)
 */
class CanaraBankParser : BankParser() {
    override val bankName: String = "Canara Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("CANBNK") || normalized.contains("CANARA")
    }
}

/**
 * Union Bank of India Parser (`UNIONB`)
 */
class UnionBankParser : BankParser() {
    override val bankName: String = "Union Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("UNIONB") || normalized.contains("UNION")
    }
}

/**
 * OneCard Credit Card Parser (`ONECARD`, `FPLCRD`)
 */
class OneCardParser : BankParser() {
    override val bankName: String = "OneCard"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("ONECARD") || normalized.contains("ONECRD") || normalized == "FPLCRD"
    }

    override fun detectIsCard(message: String): Boolean = true
}

/**
 * American Express Parser (`AMEXIN`, `AMEX`)
 */
class AmexBankParser : BankParser() {
    override val bankName: String = "American Express"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("AMEX")
    }

    override fun detectIsCard(message: String): Boolean = true
}

/**
 * Paytm Payments Bank / Wallet Parser (`PAYTMB`, `PYTMPB`)
 */
class PaytmBankParser : BankParser() {
    override val bankName: String = "Paytm Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("PAYTM") || normalized.contains("PYTM")
    }
}

/**
 * Airtel Payments Bank Parser (`AIRBNK`, `AIRTEL`)
 */
class AirtelPaymentsBankParser : BankParser() {
    override val bankName: String = "Airtel Payments Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("AIRBNK") || normalized.contains("AIRTEL")
    }
}

/**
 * RBL Bank Parser (`RBLBNK`, `RBLCRD`)
 */
class RBLBankParser : BankParser() {
    override val bankName: String = "RBL Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("RBLBNK") || normalized.contains("RBLCRD") || normalized == "RBL"
    }
}

/**
 * AU Small Finance Bank Parser (`AUBANK`, `AUSFBL`)
 */
class AUBankParser : BankParser() {
    override val bankName: String = "AU Small Finance Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("AUBANK") || normalized.contains("AUSFBL") || normalized.contains("AUBNK")
    }
}

/**
 * Bandhan Bank Parser (`BDNBNK`, `BANDHN`)
 */
class BandhanBankParser : BankParser() {
    override val bankName: String = "Bandhan Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("BDNBNK") || normalized.contains("BANDHN") || normalized.contains("BANDHAN")
    }
}

/**
 * Indian Bank Parser (`INDBNK`)
 */
class IndianBankParser : BankParser() {
    override val bankName: String = "Indian Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("INDBNK") || normalized == "INDIAN"
    }
}

/**
 * Bank of India Parser (`BOIIND`, `BOIBNK`)
 */
class BankOfIndiaParser : BankParser() {
    override val bankName: String = "Bank of India"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("BOIIND") || normalized.contains("BOIBNK") || normalized == "BOI"
    }
}

/**
 * Central Bank of India Parser (`CENTRL`, `CBIBNK`)
 */
class CentralBankParser : BankParser() {
    override val bankName: String = "Central Bank of India"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("CENTRL") || normalized.contains("CBIBNK") || normalized.contains("CBIOTP")
    }
}

/**
 * UCO Bank Parser (`UCOBNK`)
 */
class UCOBankParser : BankParser() {
    override val bankName: String = "UCO Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("UCOBNK")
    }
}

/**
 * Indian Overseas Bank Parser (`IOBCHN`, `IOBBNK`)
 */
class IOBBankParser : BankParser() {
    override val bankName: String = "Indian Overseas Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("IOBCHN") || normalized.contains("IOBBNK") || normalized == "IOB"
    }
}

/**
 * HSBC Bank Parser (`HSBCIN`, `HSBCBK`)
 */
class HSBCBankParser : BankParser() {
    override val bankName: String = "HSBC Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("HSBC")
    }
}

/**
 * Standard Chartered Bank Parser (`SCBANK`, `SCBLIN`)
 */
class StandardCharteredParser : BankParser() {
    override val bankName: String = "Standard Chartered"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("SCBANK") || normalized.contains("SCBLIN") || normalized.contains("STANCH")
    }
}

/**
 * Citi Bank Parser (`CITIBK`, `CITIIN`)
 */
class CitiBankParser : BankParser() {
    override val bankName: String = "Citi Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("CITIBK") || normalized.contains("CITIIN") || normalized == "CITI"
    }
}

/**
 * DBS Bank Parser (`DBSBNK`, `DBSINB`)
 */
class DBSBankParser : BankParser() {
    override val bankName: String = "DBS Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("DBSBNK") || normalized.contains("DBSINB") || normalized == "DBS"
    }
}

/**
 * Jupiter Money Parser (`JUPITR`)
 */
class JupiterParser : BankParser() {
    override val bankName: String = "Jupiter"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("JUPITR") || normalized.contains("JUPITER")
    }
}

/**
 * Fi Money Parser (`FIMONY`, `EPIFI`)
 */
class FiMoneyParser : BankParser() {
    override val bankName: String = "Fi Money"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("FIMONY") || normalized.contains("EPIFI")
    }
}

/**
 * Slice Parser (`SLICEP`, `SLICE`)
 */
class SliceParser : BankParser() {
    override val bankName: String = "Slice"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("SLICEP") || normalized == "SLICE"
    }
}

/**
 * South Indian Bank Parser (`SIBSMS`, `SIBBNK`)
 */
class SouthIndianBankParser : BankParser() {
    override val bankName: String = "South Indian Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("SIBSMS") || normalized.contains("SIBBNK")
    }
}

/**
 * Karur Vysya Bank Parser (`KVBSMS`, `KVBBNK`)
 */
class KarurVysyaBankParser : BankParser() {
    override val bankName: String = "Karur Vysya Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("KVBSMS") || normalized.contains("KVBBNK") || normalized == "KVB"
    }
}

/**
 * Karnataka Bank Parser (`KTKBNK`)
 */
class KarnatakaBankParser : BankParser() {
    override val bankName: String = "Karnataka Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("KTKBNK")
    }
}

/**
 * India Post Payments Bank Parser (`IPPBSM`, `DOPBNK`)
 */
class DOPBankParser : BankParser() {
    override val bankName: String = "India Post Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("IPPBSM") || normalized.contains("DOPBNK") || normalized == "IPPB"
    }
}

/**
 * IDBI Bank Parser (`IDBIBK`, `IDBIBN`)
 */
class IDBIBankParser : BankParser() {
    override val bankName: String = "IDBI Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("IDBI")
    }
}

/**
 * Bank of Maharashtra Parser (`MAHABK`, `BOMSMS`)
 */
class BankOfMaharashtraParser : BankParser() {
    override val bankName: String = "Bank of Maharashtra"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("MAHABK") || normalized.contains("BOMSMS") || normalized.contains("MAHBNK")
    }
}

/**
 * Equitas Small Finance Bank Parser (`EQUITB`, `EQUTAS`)
 */
class EquitasBankParser : BankParser() {
    override val bankName: String = "Equitas Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("EQUIT") || normalized.contains("EQUTAS")
    }
}

/**
 * City Union Bank Parser (`CUBANK`, `CUBSMS`)
 */
class CityUnionBankParser : BankParser() {
    override val bankName: String = "City Union Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("CUBANK") || normalized.contains("CUBSMS") || normalized == "CUB"
    }
}

/**
 * Saraswat Bank Parser (`SARASW`, `SRCBANK`)
 */
class SaraswatBankParser : BankParser() {
    override val bankName: String = "Saraswat Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("SARASW") || normalized.contains("SRCBNK")
    }
}

/**
 * Jio Payments Bank Parser (`JIOBNK`, `JIOPAY`)
 */
class JioPaymentsBankParser : BankParser() {
    override val bankName: String = "Jio Payments Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("JIOBNK") || normalized.contains("JIOPAY")
    }
}

/**
 * Ujjivan Small Finance Bank Parser (`UJJIVN`, `UJJBNK`)
 */
class UjjivanBankParser : BankParser() {
    override val bankName: String = "Ujjivan Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("UJJIV") || normalized.contains("UJJBNK")
    }
}

/**
 * Punjab & Sind Bank Parser (`PSBBNK`, `PSBSMS`)
 */
class PunjabSindBankParser : BankParser() {
    override val bankName: String = "Punjab & Sind Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("PSBBNK") || normalized.contains("PSBSMS")
    }
}

/**
 * Tamilnad Mercantile Bank Parser (`TMBBNK`, `TMBSMS`)
 */
class TamilnadMercantileParser : BankParser() {
    override val bankName: String = "TMB Bank"

    override fun canHandle(sender: String): Boolean {
        val normalized = sender.uppercase()
        return normalized.contains("TMBBNK") || normalized.contains("TMBSMS")
    }
}

/**
 * Generic DLT Bank / UPI / Card Fallback Parser for banks with non-standard or newly introduced
 * DLT sender IDs (e.g. cooperative banks, regional banks, or new DLT headers) when the SMS body
 * contains explicit account/card/UPI markers and a clear transaction verb + amount.
 */
class GenericDLTBankParser(
    private val inferredBankLabel: String
) : BankParser() {
    override val bankName: String = inferredBankLabel

    override fun canHandle(sender: String): Boolean = true
}
