package com.example.data

import com.example.data.local.DocumentEntity

enum class BankGroup(val labelEn: String, val labelNe: String) {
    COMMERCIAL("Commercial Banks", "वाणिज्य बैंक"),
    DEVELOPMENT("Development Banks", "विकास बैंक"),
    WALLET("Digital Wallets", "डिजिटल वालेट"),
    OTHER("Other / Custom", "अन्य / कस्टम")
}

enum class BankEmblemStyle {
    SHIELD, WAVE, DIAMOND, PILLAR, CIRCLE_RING, HEX, RIBBON, WALLET
}

data class NepalBankInfo(
    val key: String,
    val name: String,
    val shortName: String,
    val monogram: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val accentColorHex: Long = 0xFFFFFFFF,
    val swiftCode: String = "",
    val group: BankGroup = BankGroup.COMMERCIAL,
    val emblemStyle: BankEmblemStyle = BankEmblemStyle.CIRCLE_RING
)

object NepalBanks {

    val all: List<NepalBankInfo> = listOf(
        // === Class 'A' Commercial Banks of Nepal (All 20) ===
        NepalBankInfo("nabil", "Nabil Bank", "Nabil", "NB", 0xFF007A3D, 0xFF0B5D30, 0xFFFFD54F, "NARBNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.CIRCLE_RING),
        NepalBankInfo("nic_asia", "NIC Asia Bank", "NIC Asia", "NIC", 0xFFD71920, 0xFF9C0F14, 0xFFFFE082, "NICENPKA", BankGroup.COMMERCIAL, BankEmblemStyle.SHIELD),
        NepalBankInfo("global_ime", "Global IME Bank", "Global IME", "GIME", 0xFF0052A5, 0xFF003570, 0xFFE31837, "GLBBNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.WAVE),
        NepalBankInfo("nepal_investment_mega", "Nepal Investment Mega Bank", "NIMB", "NIMB", 0xFF1A3E72, 0xFF0E2547, 0xFFF5A623, "NIBLNPKT", BankGroup.COMMERCIAL, BankEmblemStyle.PILLAR),
        NepalBankInfo("himalayan", "Himalayan Bank", "HBL", "HBL", 0xFF003B71, 0xFF002447, 0xFFD4A017, "HIMANPKA", BankGroup.COMMERCIAL, BankEmblemStyle.DIAMOND),
        NepalBankInfo("everest", "Everest Bank", "Everest", "EBL", 0xFFC41E3A, 0xFF8B1228, 0xFFFFFFFF, "EVBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.RIBBON),
        NepalBankInfo("standard_chartered", "Standard Chartered Nepal", "SCB", "SC", 0xFF0072AA, 0xFF009A44, 0xFFFFFFFF, "SCBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.WAVE),
        NepalBankInfo("nepal_sbi", "Nepal SBI Bank", "SBI Nepal", "SBI", 0xFF003399, 0xFF1A56C4, 0xFFE1F5FE, "NSBINPKA", BankGroup.COMMERCIAL, BankEmblemStyle.CIRCLE_RING),
        NepalBankInfo("rbb", "Rastriya Banijya Bank", "RBB", "RBB", 0xFF005A9C, 0xFF003D6B, 0xFFFFD54F, "RBBANPKA", BankGroup.COMMERCIAL, BankEmblemStyle.PILLAR),
        NepalBankInfo("nepal_bank", "Nepal Bank Limited", "Nepal Bank", "NBL", 0xFF0D47A1, 0xFF1976D2, 0xFFFFD54F, "NEBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.SHIELD),
        NepalBankInfo("adbl", "Agricultural Development Bank", "ADBL", "ADBL", 0xFF2E7D32, 0xFF1B5E20, 0xFFA5D6A7, "ADBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.HEX),
        NepalBankInfo("prabhu", "Prabhu Bank", "Prabhu", "PB", 0xFFE31837, 0xFFA60F26, 0xFFFFD54F, "PRVUNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.DIAMOND),
        NepalBankInfo("sanima", "Sanima Bank", "Sanima", "SNM", 0xFF004B8D, 0xFF006D77, 0xFFB2DFDB, "SNMANPKA", BankGroup.COMMERCIAL, BankEmblemStyle.CIRCLE_RING),
        NepalBankInfo("siddhartha", "Siddhartha Bank", "Siddhartha", "SBL", 0xFFF59E0B, 0xFFB45309, 0xFF1F2937, "SIDDNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.HEX),
        NepalBankInfo("nmb", "NMB Bank", "NMB", "NMB", 0xFF00704A, 0xFF004D33, 0xFFFFC107, "NMBBNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.WAVE),
        NepalBankInfo("kumari", "Kumari Bank", "Kumari", "KBL", 0xFF003A70, 0xFF005792, 0xFFF59E0B, "KMBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.RIBBON),
        NepalBankInfo("laxmi_sunrise", "Laxmi Sunrise Bank", "Laxmi Sunrise", "LSB", 0xFFF26522, 0xFFC2410C, 0xFFFFE082, "LXBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.CIRCLE_RING),
        NepalBankInfo("machhapuchchhre", "Machhapuchchhre Bank", "MBL", "MBL", 0xFF005DAA, 0xFF003E73, 0xFFEF4444, "MBLNNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.DIAMOND),
        NepalBankInfo("citizens", "Citizens Bank International", "Citizens", "CZB", 0xFF1565C0, 0xFF0D47A1, 0xFF64B5F6, "CTZNNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.SHIELD),
        NepalBankInfo("prime_commercial", "Prime Commercial Bank", "Prime Bank", "PCB", 0xFF0B4F6C, 0xFF01BAEF, 0xFFFFFFFF, "PCBLNPKA", BankGroup.COMMERCIAL, BankEmblemStyle.PILLAR),

        // === Major National Development Banks (Class 'B') ===
        NepalBankInfo("muktinath", "Muktinath Bikas Bank", "Muktinath", "MNB", 0xFF006837, 0xFF004A27, 0xFFFFC107, "MNBLNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.CIRCLE_RING),
        NepalBankInfo("garima", "Garima Bikas Bank", "Garima", "GBB", 0xFF2E3192, 0xFF1B1F66, 0xFFFDE68A, "GBBLNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.SHIELD),
        NepalBankInfo("jyoti", "Jyoti Bikas Bank", "Jyoti", "JBB", 0xFFD84315, 0xFF9C2E0C, 0xFFFFD54F, "JBBLNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.DIAMOND),
        NepalBankInfo("shine_resunga", "Shine Resunga Dev. Bank", "Shine Resunga", "SRD", 0xFF0277BD, 0xFF014F86, 0xFF81D4FA, "SRDBNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.WAVE),
        NepalBankInfo("mahalaxmi", "Mahalaxmi Bikas Bank", "Mahalaxmi", "MLB", 0xFFAD1457, 0xFF7A0D3D, 0xFFF8BBD0, "MLBLNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.HEX),
        NepalBankInfo("kamana_sewa", "Kamana Sewa Bikas Bank", "Kamana Sewa", "KSB", 0xFF00897B, 0xFF005B52, 0xFFE0F2F1, "KSBBNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.RIBBON),
        NepalBankInfo("lumbini", "Lumbini Bikas Bank", "Lumbini", "LBB", 0xFF388E3C, 0xFF1B5E20, 0xFFC8E6C9, "LBBLNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.CIRCLE_RING),
        NepalBankInfo("shangrila", "Shangrila Dev. Bank", "Shangrila", "SDB", 0xFF5D4037, 0xFF3E2723, 0xFFFFCC80, "SADBNPKA", BankGroup.DEVELOPMENT, BankEmblemStyle.PILLAR),
        NepalBankInfo("sindhu", "Sindhu Bikas Bank", "Sindhu", "SIB", 0xFF00838F, 0xFF005662, 0xFFB2EBF2, "", BankGroup.DEVELOPMENT, BankEmblemStyle.WAVE),
        NepalBankInfo("green_dev", "Green Development Bank", "Green Dev.", "GDB", 0xFF43A047, 0xFF2E7D32, 0xFFFFFFFF, "", BankGroup.DEVELOPMENT, BankEmblemStyle.HEX),

        // === Digital Wallets & Payment Networks ===
        NepalBankInfo("esewa", "eSewa", "eSewa", "eS", 0xFF60BB46, 0xFF3F8E2A, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.WALLET),
        NepalBankInfo("khalti", "Khalti", "Khalti", "Kh", 0xFF5C2D91, 0xFF3E1D63, 0xFFFFD54F, "", BankGroup.WALLET, BankEmblemStyle.WALLET),
        NepalBankInfo("ime_pay", "IME Pay", "IME Pay", "IME", 0xFFE21D24, 0xFFA31217, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.WALLET),
        NepalBankInfo("connect_ips", "ConnectIPS", "connectIPS", "IPS", 0xFF0B4EA2, 0xFF07346E, 0xFFE3F2FD, "", BankGroup.WALLET, BankEmblemStyle.WALLET),
        NepalBankInfo("prabhu_pay", "PrabhuPAY", "PrabhuPAY", "PP", 0xFFD32F2F, 0xFF9A0007, 0xFFFFEB3B, "", BankGroup.WALLET, BankEmblemStyle.WALLET),
        NepalBankInfo("fonepay", "Fonepay", "Fonepay", "FP", 0xFFC62828, 0xFF8E0000, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.WALLET),

        // === Custom / Cooperative Bank ===
        NepalBankInfo("custom", "Other Bank / Cooperative", "Other", "BK", 0xFF8B1E2E, 0xFF5A111C, 0xFFFDE68A, "", BankGroup.OTHER, BankEmblemStyle.PILLAR)
    )

    fun findByKey(key: String?): NepalBankInfo? {
        if (key.isNullOrBlank()) return null
        return all.find { it.key.equals(key, ignoreCase = true) }
    }

    fun findByKeyOrName(bankKey: String?, bankName: String?): NepalBankInfo {
        findByKey(bankKey)?.let { return it }
        if (!bankName.isNullOrBlank()) {
            val q = bankName.trim().lowercase()
            all.find {
                it.key != "custom" && (
                    it.name.lowercase() == q ||
                        it.shortName.lowercase() == q ||
                        q.contains(it.shortName.lowercase()) ||
                        q.contains(it.name.lowercase())
                    )
            }?.let { return it }
        }
        return all.last()
    }
}

data class BankAccountMeta(
    val bankKey: String = "custom",
    val accountHolder: String = "",
    val accountType: String = "Saving",
    val swiftCode: String = "",
    val customLogoPath: String? = null,
    val userNote: String = ""
)

object BankAccountCodec {
    private const val PREFIX = "[BANK]"
    private const val SEP = ";;"

    fun encodeNotes(meta: BankAccountMeta): String {
        val parts = mutableListOf<String>()
        if (meta.bankKey.isNotBlank()) parts += "k=${meta.bankKey}"
        if (meta.accountHolder.isNotBlank()) parts += "h=${meta.accountHolder.replace(SEP, " ").trim()}"
        if (meta.accountType.isNotBlank()) parts += "t=${meta.accountType.replace(SEP, " ").trim()}"
        if (meta.swiftCode.isNotBlank()) parts += "s=${meta.swiftCode.replace(SEP, " ").trim().uppercase()}"
        if (!meta.customLogoPath.isNullOrBlank()) parts += "l=${meta.customLogoPath.trim()}"
        if (meta.userNote.isNotBlank()) parts += "n=${meta.userNote.replace(SEP, " ").trim()}"
        return "$PREFIX${parts.joinToString(SEP)}"
    }

    fun decodeNotes(rawNotes: String): BankAccountMeta {
        if (!rawNotes.startsWith(PREFIX)) {
            return BankAccountMeta(userNote = rawNotes.trim())
        }
        val body = rawNotes.removePrefix(PREFIX)
        var bankKey = "custom"
        var holder = ""
        var type = "Saving"
        var swift = ""
        var logo: String? = null
        var note = ""
        body.split(SEP).forEach { token ->
            val idx = token.indexOf('=')
            if (idx > 0) {
                val k = token.substring(0, idx)
                val v = token.substring(idx + 1)
                when (k) {
                    "k" -> bankKey = v
                    "h" -> holder = v
                    "t" -> type = v
                    "s" -> swift = v
                    "l" -> logo = v.ifBlank { null }
                    "n" -> note = v
                }
            }
        }
        return BankAccountMeta(
            bankKey = bankKey,
            accountHolder = holder,
            accountType = type,
            swiftCode = swift,
            customLogoPath = logo,
            userNote = note
        )
    }

    fun formatShareText(
        doc: DocumentEntity,
        fallbackMemberName: String?,
        isNepali: Boolean = false
    ): String {
        val meta = decodeNotes(doc.notes)
        val holder = meta.accountHolder.ifBlank { fallbackMemberName.orEmpty() }
        val swift = meta.swiftCode.ifBlank { NepalBanks.findByKeyOrName(meta.bankKey, doc.name).swiftCode }
        return buildString {
            appendLine(doc.name)
            if (holder.isNotBlank()) {
                appendLine(if (isNepali) "खातावाला: $holder" else "Account Holder: $holder")
            }
            if (doc.documentNumber.isNotBlank()) {
                appendLine(if (isNepali) "खाता नं: ${doc.documentNumber}" else "Account No: ${doc.documentNumber}")
            }
            if (doc.issuingAuthority.isNotBlank()) {
                appendLine(if (isNepali) "शाखा: ${doc.issuingAuthority}" else "Branch: ${doc.issuingAuthority}")
            }
            if (meta.accountType.isNotBlank()) {
                appendLine(if (isNepali) "खाताको प्रकार: ${meta.accountType}" else "Account Type: ${meta.accountType}")
            }
            if (swift.isNotBlank()) {
                appendLine("SWIFT: $swift")
            }
            if (meta.userNote.isNotBlank()) {
                appendLine(if (isNepali) "नोट: ${meta.userNote}" else "Note: ${meta.userNote}")
            }
        }.trim()
    }

    fun formatOneLineSummary(
        doc: DocumentEntity,
        fallbackMemberName: String?
    ): String {
        val meta = decodeNotes(doc.notes)
        val holder = meta.accountHolder.ifBlank { fallbackMemberName.orEmpty() }
        return listOfNotNull(
            doc.name.takeIf { it.isNotBlank() },
            holder.takeIf { it.isNotBlank() },
            doc.documentNumber.takeIf { it.isNotBlank() },
            doc.issuingAuthority.takeIf { it.isNotBlank() },
            meta.accountType.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
    }
}
