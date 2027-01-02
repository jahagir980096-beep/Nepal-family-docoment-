package com.example.data

import com.example.data.local.DocumentEntity

enum class BankGroup(val labelEn: String, val labelNe: String) {
    COMMERCIAL("Commercial (Class A)", "वाणिज्य बैंक (क)"),
    DEVELOPMENT("Development (Class B)", "विकास बैंक (ख)"),
    FINANCE("Finance (Class C)", "फाइनान्स (ग)"),
    MICROFINANCE("Microfinance (Class D)", "लघुवित्त (घ)"),
    WALLET("Digital Wallets", "डिजिटल वालेट"),
    OTHER("NRB / Cooperative", "रा.बैं. / सहकारी")
}

enum class BankEmblemStyle {
    SBI_KEYHOLE,
    MOUNTAIN_PEAK,
    TWIN_PEAKS,
    RISING_SUN,
    SC_TWIST,
    GLOBE_ARC,
    CREST_SHIELD,
    LEAF_GRAIN,
    CROWN_FLAME,
    HERITAGE_PILLAR,
    NABIL_CREST,
    SIDDHARTHA_GEM,
    ESEWA_BADGE,
    KHALTI_POCKET,
    QR_PAY,
    LINK_IPS,
    WALLET_BADGE,
    FINANCE_HEX,
    MICRO_RING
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
    val emblemStyle: BankEmblemStyle = BankEmblemStyle.CREST_SHIELD,
    val aliases: List<String> = emptyList(),
    val darkText: Boolean = false
)

object NepalBanks {

    /** Top popular Nepal banks & wallets for instant 1-tap selection. */
    val popularKeys: List<String> = listOf(
        "nabil", "nic_asia", "global_ime", "nepal_investment_mega",
        "himalayan", "everest", "nepal_sbi", "rbb",
        "adbl", "prabhu", "siddhartha", "laxmi_sunrise",
        "muktinath", "esewa", "khalti", "ime_pay"
    )

    val all: List<NepalBankInfo> = listOf(
        // =========================================================================
        // Class 'A' Commercial Banks of Nepal (All 20 NRB-licensed Commercial Banks)
        // =========================================================================
        NepalBankInfo(
            key = "nabil",
            name = "Nabil Bank",
            shortName = "Nabil",
            monogram = "NABIL",
            primaryColorHex = 0xFF00833E,
            secondaryColorHex = 0xFF005B2A,
            accentColorHex = 0xFFA7F3D0,
            swiftCode = "NARBNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.NABIL_CREST,
            aliases = listOf("nabil", "nabil bank", "nbb", "nepal bangladesh bank", "narb")
        ),
        NepalBankInfo(
            key = "nic_asia",
            name = "NIC Asia Bank",
            shortName = "NIC Asia",
            monogram = "NIC",
            primaryColorHex = 0xFFD71920,
            secondaryColorHex = 0xFF9E1016,
            accentColorHex = 0xFFFFFFFF,
            swiftCode = "NICENPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("nic", "nic asia", "nicasia", "nic bank", "bank of asia")
        ),
        NepalBankInfo(
            key = "global_ime",
            name = "Global IME Bank",
            shortName = "Global IME",
            monogram = "GIME",
            primaryColorHex = 0xFF004B9B,
            secondaryColorHex = 0xFF002F6C,
            accentColorHex = 0xFFE31837,
            swiftCode = "GLBBNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("global", "global ime", "gibl", "bok", "bank of kathmandu", "janata bank", "commerz and trust")
        ),
        NepalBankInfo(
            key = "nepal_investment_mega",
            name = "Nepal Investment Mega Bank",
            shortName = "NIMB",
            monogram = "NIMB",
            primaryColorHex = 0xFF8E1537,
            secondaryColorHex = 0xFF102A5C,
            accentColorHex = 0xFFF5B727,
            swiftCode = "NIBLNPKT",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.CROWN_FLAME,
            aliases = listOf("nimb", "nibl", "mega", "mega bank", "nepal investment", "nepal investment bank")
        ),
        NepalBankInfo(
            key = "himalayan",
            name = "Himalayan Bank",
            shortName = "Himalayan",
            monogram = "HBL",
            primaryColorHex = 0xFF003876,
            secondaryColorHex = 0xFF00214D,
            accentColorHex = 0xFFE2B026,
            swiftCode = "HIMANPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.MOUNTAIN_PEAK,
            aliases = listOf("hbl", "himalayan", "civil", "civil bank")
        ),
        NepalBankInfo(
            key = "everest",
            name = "Everest Bank",
            shortName = "Everest",
            monogram = "EBL",
            primaryColorHex = 0xFFC8102E,
            secondaryColorHex = 0xFF8E0A20,
            accentColorHex = 0xFFFFFFFF,
            swiftCode = "EVBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.MOUNTAIN_PEAK,
            aliases = listOf("ebl", "everest", "everest bank")
        ),
        NepalBankInfo(
            key = "standard_chartered",
            name = "Standard Chartered Nepal",
            shortName = "SCB Nepal",
            monogram = "SCB",
            primaryColorHex = 0xFF0072AA,
            secondaryColorHex = 0xFF009A44,
            accentColorHex = 0xFFFFFFFF,
            swiftCode = "SCBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.SC_TWIST,
            aliases = listOf("scb", "sc", "standard chartered", "grindlays")
        ),
        NepalBankInfo(
            key = "nepal_sbi",
            name = "Nepal SBI Bank",
            shortName = "SBI Nepal",
            monogram = "SBI",
            primaryColorHex = 0xFF1D4ED8,
            secondaryColorHex = 0xFF1E1B4B,
            accentColorHex = 0xFF38BDF8,
            swiftCode = "NSBINPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.SBI_KEYHOLE,
            aliases = listOf("sbi", "nsbi", "nepal sbi", "state bank of india")
        ),
        NepalBankInfo(
            key = "rbb",
            name = "Rastriya Banijya Bank",
            shortName = "RBB",
            monogram = "RBB",
            primaryColorHex = 0xFF005BAC,
            secondaryColorHex = 0xFF003B73,
            accentColorHex = 0xFFFFD54F,
            swiftCode = "RBBANPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.HERITAGE_PILLAR,
            aliases = listOf("rbb", "rastriya banijya", "banijya bank", "राष्ट्रिय वाणिज्य बैंक")
        ),
        NepalBankInfo(
            key = "nepal_bank",
            name = "Nepal Bank Limited",
            shortName = "Nepal Bank",
            monogram = "NBL",
            primaryColorHex = 0xFF004A8F,
            secondaryColorHex = 0xFF002D5A,
            accentColorHex = 0xFFF4C430,
            swiftCode = "NEBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.HERITAGE_PILLAR,
            aliases = listOf("nbl", "nepal bank", "nepal bank limited", "नेपाल बैंक")
        ),
        NepalBankInfo(
            key = "adbl",
            name = "Agricultural Development Bank",
            shortName = "ADBL",
            monogram = "ADBL",
            primaryColorHex = 0xFF1B7F3A,
            secondaryColorHex = 0xFF105225,
            accentColorHex = 0xFFA7F3D0,
            swiftCode = "ADBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.LEAF_GRAIN,
            aliases = listOf("adbl", "krishi", "krishi bikas", "agricultural development", "कृषि विकास बैंक")
        ),
        NepalBankInfo(
            key = "prabhu",
            name = "Prabhu Bank",
            shortName = "Prabhu",
            monogram = "PRABHU",
            primaryColorHex = 0xFFD71920,
            secondaryColorHex = 0xFF991015,
            accentColorHex = 0xFFFFD54F,
            swiftCode = "PRVUNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.CROWN_FLAME,
            aliases = listOf("prabhu", "prvu", "century", "century bank", "kist bank", "grand bank")
        ),
        NepalBankInfo(
            key = "sanima",
            name = "Sanima Bank",
            shortName = "Sanima",
            monogram = "SANIMA",
            primaryColorHex = 0xFF0054A6,
            secondaryColorHex = 0xFF007B5F,
            accentColorHex = 0xFF86EFAC,
            swiftCode = "SNMANPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.LEAF_GRAIN,
            aliases = listOf("sanima", "snma")
        ),
        NepalBankInfo(
            key = "siddhartha",
            name = "Siddhartha Bank",
            shortName = "Siddhartha",
            monogram = "SBL",
            primaryColorHex = 0xFFF4A900,
            secondaryColorHex = 0xFFD97706,
            accentColorHex = 0xFF7B1E26,
            swiftCode = "SIDDNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.SIDDHARTHA_GEM,
            aliases = listOf("sbl", "siddhartha", "sidd"),
            darkText = true
        ),
        NepalBankInfo(
            key = "nmb",
            name = "NMB Bank",
            shortName = "NMB",
            monogram = "NMB",
            primaryColorHex = 0xFF00529B,
            secondaryColorHex = 0xFF007A4D,
            accentColorHex = 0xFFFFC107,
            swiftCode = "NMBBNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("nmb", "nmb bank", "om development", "kanchan development")
        ),
        NepalBankInfo(
            key = "kumari",
            name = "Kumari Bank",
            shortName = "Kumari",
            monogram = "KBL",
            primaryColorHex = 0xFF004B8D,
            secondaryColorHex = 0xFF002F5D,
            accentColorHex = 0xFFF59E0B,
            swiftCode = "KMBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.CROWN_FLAME,
            aliases = listOf("kbl", "kumari", "ncc", "ncc bank", "nepal credit and commerce")
        ),
        NepalBankInfo(
            key = "laxmi_sunrise",
            name = "Laxmi Sunrise Bank",
            shortName = "Laxmi Sunrise",
            monogram = "LSB",
            primaryColorHex = 0xFFF37021,
            secondaryColorHex = 0xFFC2410C,
            accentColorHex = 0xFFFFEB3B,
            swiftCode = "LXBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.RISING_SUN,
            aliases = listOf("lsb", "laxmi", "laxmi bank", "sunrise", "sunrise bank", "lxbl")
        ),
        NepalBankInfo(
            key = "machhapuchchhre",
            name = "Machhapuchchhre Bank",
            shortName = "MBL",
            monogram = "MBL",
            primaryColorHex = 0xFF005BAA,
            secondaryColorHex = 0xFF00386B,
            accentColorHex = 0xFFE31837,
            swiftCode = "MBLNNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.TWIN_PEAKS,
            aliases = listOf("mbl", "machhapuchchhre", "machhapuchhre", "fishtail")
        ),
        NepalBankInfo(
            key = "citizens",
            name = "Citizens Bank International",
            shortName = "Citizens",
            monogram = "CZB",
            primaryColorHex = 0xFF0066B3,
            secondaryColorHex = 0xFF004080,
            accentColorHex = 0xFF7DD3FC,
            swiftCode = "CTZNNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.CREST_SHIELD,
            aliases = listOf("czb", "ctzn", "citizens", "citizens bank", "tinau bikas", "srijana finance")
        ),
        NepalBankInfo(
            key = "prime_commercial",
            name = "Prime Commercial Bank",
            shortName = "Prime Bank",
            monogram = "PCB",
            primaryColorHex = 0xFF005F8C,
            secondaryColorHex = 0xFF0088C2,
            accentColorHex = 0xFFE0F2FE,
            swiftCode = "PCBLNPKA",
            group = BankGroup.COMMERCIAL,
            emblemStyle = BankEmblemStyle.CREST_SHIELD,
            aliases = listOf("pcb", "pcbl", "prime", "prime bank", "kailash bikas")
        ),

        // =========================================================================
        // Class 'B' Development Banks of Nepal (All 17 NRB-licensed Dev. Banks)
        // =========================================================================
        NepalBankInfo(
            key = "muktinath",
            name = "Muktinath Bikas Bank",
            shortName = "Muktinath",
            monogram = "MNB",
            primaryColorHex = 0xFF006837,
            secondaryColorHex = 0xFF004424,
            accentColorHex = 0xFFFFC107,
            swiftCode = "MNBLNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.LEAF_GRAIN,
            aliases = listOf("mnb", "mnbbl", "muktinath")
        ),
        NepalBankInfo(
            key = "garima",
            name = "Garima Bikas Bank",
            shortName = "Garima",
            monogram = "GBB",
            primaryColorHex = 0xFF1D3B8B,
            secondaryColorHex = 0xFF112459,
            accentColorHex = 0xFFFDE047,
            swiftCode = "GBBLNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.CREST_SHIELD,
            aliases = listOf("gbb", "gbbl", "garima")
        ),
        NepalBankInfo(
            key = "jyoti",
            name = "Jyoti Bikas Bank",
            shortName = "Jyoti",
            monogram = "JBB",
            primaryColorHex = 0xFFD84315,
            secondaryColorHex = 0xFF9C2E0C,
            accentColorHex = 0xFFFFE082,
            swiftCode = "JBBLNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.RISING_SUN,
            aliases = listOf("jbb", "jbbl", "jyoti")
        ),
        NepalBankInfo(
            key = "shine_resunga",
            name = "Shine Resunga Development Bank",
            shortName = "Shine Resunga",
            monogram = "SRDB",
            primaryColorHex = 0xFF0277BD,
            secondaryColorHex = 0xFF014F86,
            accentColorHex = 0xFFBAE6FD,
            swiftCode = "SRDBNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.RISING_SUN,
            aliases = listOf("shine", "resunga", "srdb", "shine resunga")
        ),
        NepalBankInfo(
            key = "mahalaxmi",
            name = "Mahalaxmi Bikas Bank",
            shortName = "Mahalaxmi",
            monogram = "MLB",
            primaryColorHex = 0xFFAD1457,
            secondaryColorHex = 0xFF7A0D3D,
            accentColorHex = 0xFFFCE7F3,
            swiftCode = "MLBLNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.CROWN_FLAME,
            aliases = listOf("mlb", "mlbl", "mahalaxmi")
        ),
        NepalBankInfo(
            key = "kamana_sewa",
            name = "Kamana Sewa Bikas Bank",
            shortName = "Kamana Sewa",
            monogram = "KSBB",
            primaryColorHex = 0xFF00796B,
            secondaryColorHex = 0xFF004D40,
            accentColorHex = 0xFFB2DFDB,
            swiftCode = "KSBBNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("ksbb", "ksbbl", "kamana", "kamana sewa")
        ),
        NepalBankInfo(
            key = "lumbini",
            name = "Lumbini Bikas Bank",
            shortName = "Lumbini",
            monogram = "LBB",
            primaryColorHex = 0xFF2E7D32,
            secondaryColorHex = 0xFF1B5E20,
            accentColorHex = 0xFFFDE68A,
            swiftCode = "LBBLNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.HERITAGE_PILLAR,
            aliases = listOf("lbb", "lbbl", "lumbini")
        ),
        NepalBankInfo(
            key = "shangrila",
            name = "Shangrila Development Bank",
            shortName = "Shangrila",
            monogram = "SDB",
            primaryColorHex = 0xFF5D4037,
            secondaryColorHex = 0xFF3E2723,
            accentColorHex = 0xFFFFCC80,
            swiftCode = "SADBNPKA",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.MOUNTAIN_PEAK,
            aliases = listOf("sdb", "sadb", "shangrila")
        ),
        NepalBankInfo(
            key = "excel_dev",
            name = "Excel Development Bank",
            shortName = "Excel Dev.",
            monogram = "EDBL",
            primaryColorHex = 0xFF0D47A1,
            secondaryColorHex = 0xFF082E6B,
            accentColorHex = 0xFFF59E0B,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.CREST_SHIELD,
            aliases = listOf("excel", "edbl", "excel development")
        ),
        NepalBankInfo(
            key = "miteri",
            name = "Miteri Development Bank",
            shortName = "Miteri",
            monogram = "MDB",
            primaryColorHex = 0xFF1565C0,
            secondaryColorHex = 0xFF0D47A1,
            accentColorHex = 0xFF81D4FA,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("miteri", "mdb", "mdbl")
        ),
        NepalBankInfo(
            key = "saptakoshi",
            name = "Saptakoshi Development Bank",
            shortName = "Saptakoshi",
            monogram = "SKDB",
            primaryColorHex = 0xFF00695C,
            secondaryColorHex = 0xFF004D40,
            accentColorHex = 0xFF80CBC4,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("saptakoshi", "skdb", "sapdbl")
        ),
        NepalBankInfo(
            key = "sindhu",
            name = "Sindhu Bikas Bank",
            shortName = "Sindhu",
            monogram = "SIB",
            primaryColorHex = 0xFF00838F,
            secondaryColorHex = 0xFF005662,
            accentColorHex = 0xFFB2EBF2,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.MOUNTAIN_PEAK,
            aliases = listOf("sindhu", "sib", "sindu")
        ),
        NepalBankInfo(
            key = "green_dev",
            name = "Green Development Bank",
            shortName = "Green Dev.",
            monogram = "GDB",
            primaryColorHex = 0xFF2E7D32,
            secondaryColorHex = 0xFF1B5E20,
            accentColorHex = 0xFFBBF7D0,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.LEAF_GRAIN,
            aliases = listOf("green", "grdbl", "green development")
        ),
        NepalBankInfo(
            key = "corporate_dev",
            name = "Corporate Development Bank",
            shortName = "Corporate Dev.",
            monogram = "CDBL",
            primaryColorHex = 0xFF283593,
            secondaryColorHex = 0xFF1A237E,
            accentColorHex = 0xFFC5CAE9,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.HERITAGE_PILLAR,
            aliases = listOf("corporate", "corbl", "corporate development")
        ),
        NepalBankInfo(
            key = "karnali_dev",
            name = "Karnali Development Bank",
            shortName = "Karnali Dev.",
            monogram = "KDBL",
            primaryColorHex = 0xFF1E40AF,
            secondaryColorHex = 0xFF1E3A8A,
            accentColorHex = 0xFF93C5FD,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.MOUNTAIN_PEAK,
            aliases = listOf("karnali", "krbl", "karnali development")
        ),
        NepalBankInfo(
            key = "narayani_dev",
            name = "Narayani Development Bank",
            shortName = "Narayani Dev.",
            monogram = "NDBL",
            primaryColorHex = 0xFF0369A1,
            secondaryColorHex = 0xFF0C4A6E,
            accentColorHex = 0xFF7DD3FC,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.GLOBE_ARC,
            aliases = listOf("narayani", "nabbc", "narayani development")
        ),
        NepalBankInfo(
            key = "salapa",
            name = "Salapa Bikas Bank",
            shortName = "Salapa",
            monogram = "SLB",
            primaryColorHex = 0xFF3F6212,
            secondaryColorHex = 0xFF1A2E05,
            accentColorHex = 0xFFD9F99D,
            swiftCode = "",
            group = BankGroup.DEVELOPMENT,
            emblemStyle = BankEmblemStyle.MOUNTAIN_PEAK,
            aliases = listOf("salapa", "slb", "salapa bikas")
        ),

        // =========================================================================
        // Class 'C' Finance Companies of Nepal (All 17 NRB-licensed Finance Cos.)
        // =========================================================================
        NepalBankInfo("goodwill_finance", "Goodwill Finance", "Goodwill", "GWF", 0xFF0F766E, 0xFF115E59, 0xFF99F6E4, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("goodwill", "gfcl")),
        NepalBankInfo("icfc_finance", "ICFC Finance", "ICFC", "ICFC", 0xFF1D4ED8, 0xFF1E3A8A, 0xFFBFDBFE, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("icfc")),
        NepalBankInfo("manjushree_finance", "Manjushree Finance", "Manjushree", "MFIL", 0xFF9A3412, 0xFF7C2D12, 0xFFFED7AA, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("manjushree", "mfil")),
        NepalBankInfo("pokhara_finance", "Pokhara Finance", "Pokhara Fin.", "PFL", 0xFF0369A1, 0xFF075985, 0xFFBAE6FD, "", BankGroup.FINANCE, BankEmblemStyle.TWIN_PEAKS, listOf("pokhara finance", "pfl")),
        NepalBankInfo("best_finance", "Best Finance", "Best Fin.", "BFC", 0xFF7C3AED, 0xFF5B21B6, 0xFFDDD6FE, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("best finance", "bfc")),
        NepalBankInfo("central_finance", "Central Finance", "Central Fin.", "CFCL", 0xFFB91C1C, 0xFF7F1D1D, 0xFFFECACA, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("central finance", "cfcl")),
        NepalBankInfo("guheshwori_finance", "Guheshwori Merchant Banking & Finance", "Guheshwori", "GMFIL", 0xFF6D28D9, 0xFF4C1D95, 0xFFEDE9FE, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("guheshwori", "gmfil")),
        NepalBankInfo("gurkhas_finance", "Gurkhas Finance", "Gurkhas Fin.", "GUFL", 0xFF991B1B, 0xFF7F1D1D, 0xFFFDE68A, "", BankGroup.FINANCE, BankEmblemStyle.CREST_SHIELD, listOf("gurkhas", "gorkha finance", "gufl")),
        NepalBankInfo("janaki_finance", "Janaki Finance", "Janaki Fin.", "JFL", 0xFFB45309, 0xFF78350F, 0xFFFDE68A, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("janaki finance", "jfl")),
        NepalBankInfo("multipurpose_finance", "Multipurpose Finance", "Multipurpose", "MPFL", 0xFF047857, 0xFF065F46, 0xFFA7F3D0, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("multipurpose", "mpfl")),
        NepalBankInfo("nepal_finance", "Nepal Finance", "Nepal Fin.", "NFS", 0xFF1E3A8A, 0xFF172554, 0xFFFDE047, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("nepal finance", "nfs")),
        NepalBankInfo("progressive_finance", "Progressive Finance", "Progressive", "PROFL", 0xFF0E7490, 0xFF155E75, 0xFFA5F3FC, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("progressive", "profl")),
        NepalBankInfo("reliance_finance", "Reliance Finance", "Reliance Fin.", "RLFL", 0xFF1D4ED8, 0xFF1E40AF, 0xFF93C5FD, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("reliance finance", "rlfl")),
        NepalBankInfo("samriddhi_finance", "Samriddhi Finance", "Samriddhi", "SFCL", 0xFF15803D, 0xFF166534, 0xFFBBF7D0, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("samriddhi", "sfcl")),
        NepalBankInfo("shree_investment", "Shree Investment & Finance", "Shree Inv.", "SIFC", 0xFF4338CA, 0xFF312E81, 0xFFC7D2FE, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("shree investment", "sifc")),
        NepalBankInfo("capital_merchant", "Capital Merchant Banking & Finance", "Capital MBF", "CMBF", 0xFF374151, 0xFF1F2937, 0xFFE5E7EB, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("capital merchant", "cmbf")),
        NepalBankInfo("nepal_share_markets", "Nepal Share Markets & Finance", "NSMF", "NSMF", 0xFF4B5563, 0xFF1F2937, 0xFFD1D5DB, "", BankGroup.FINANCE, BankEmblemStyle.FINANCE_HEX, listOf("nepal share markets", "nsmf")),

        // =========================================================================
        // Class 'D' Major Microfinance / Laghubitta Institutions
        // =========================================================================
        NepalBankInfo("forward_microfinance", "Forward Microfinance Laghubitta", "Forward", "FOWAD", 0xFF15803D, 0xFF14532D, 0xFFBBF7D0, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("forward", "fowad", "forward microfinance")),
        NepalBankInfo("jeevan_bikas", "Jeevan Bikas Laghubitta", "Jeevan Bikas", "JBLB", 0xFF00796B, 0xFF004D40, 0xFFB2DFDB, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("jeevan bikas", "jblb", "jiwan bikas")),
        NepalBankInfo("chhimek_laghubitta", "Chhimek Laghubitta", "Chhimek", "CBBL", 0xFF1E40AF, 0xFF1E3A8A, 0xFFBFDBFE, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("chhimek", "cbbl")),
        NepalBankInfo("nirdhan_utthan", "Nirdhan Utthan Laghubitta", "Nirdhan", "NUBL", 0xFF047857, 0xFF064E3B, 0xFFA7F3D0, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("nirdhan", "nubl")),
        NepalBankInfo("swabalamban_laghubitta", "Swabalamban Laghubitta", "Swabalamban", "SWBBL", 0xFF0F766E, 0xFF134E4A, 0xFF99F6E4, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("swabalamban", "swbbl")),
        NepalBankInfo("deprosc_laghubitta", "Deprosc Laghubitta", "Deprosc", "DDBL", 0xFF0369A1, 0xFF0C4A6E, 0xFFBAE6FD, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("deprosc", "ddbl")),
        NepalBankInfo("sana_kisan", "Sana Kisan Bikas Laghubitta", "Sana Kisan", "SKBBL", 0xFF2E7D32, 0xFF1B5E20, 0xFFFDE68A, "", BankGroup.MICROFINANCE, BankEmblemStyle.LEAF_GRAIN, listOf("sana kisan", "skbbl")),
        NepalBankInfo("nic_asia_laghubitta", "NIC Asia Laghubitta", "NIC Laghubitta", "NICLBSL", 0xFFC81E1E, 0xFF991B1B, 0xFFFECACA, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("nic asia laghubitta", "niclbsl")),
        NepalBankInfo("rsdc_laghubitta", "RSDC Laghubitta", "RSDC", "RSDC", 0xFF4338CA, 0xFF312E81, 0xFFC7D2FE, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("rsdc")),
        NepalBankInfo("first_microfinance", "First Microfinance Laghubitta", "First Micro", "FMDBL", 0xFF0D9488, 0xFF115E59, 0xFF99F6E4, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("first microfinance", "fmdbl")),
        NepalBankInfo("national_laghubitta", "National Laghubitta", "National Lagh.", "NMFBS", 0xFF1D4ED8, 0xFF1E3A8A, 0xFFDBEAFE, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("national laghubitta", "nmfbs", "national microfinance")),
        NepalBankInfo("global_ime_laghubitta", "Global IME Laghubitta", "GIME Lagh.", "GILB", 0xFF004B9B, 0xFF003366, 0xFFE31837, "", BankGroup.MICROFINANCE, BankEmblemStyle.MICRO_RING, listOf("global ime laghubitta", "gilb")),

        // =========================================================================
        // Nepal Digital Wallets & Payment Networks
        // =========================================================================
        NepalBankInfo("esewa", "eSewa", "eSewa", "e", 0xFF60BB46, 0xFF419B28, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.ESEWA_BADGE, listOf("esewa", "e-sewa", "इसेवा")),
        NepalBankInfo("khalti", "Khalti", "Khalti", "K", 0xFF5C2D91, 0xFF3E1D63, 0xFFFFC107, "", BankGroup.WALLET, BankEmblemStyle.KHALTI_POCKET, listOf("khalti", "खल्ती")),
        NepalBankInfo("ime_pay", "IME Pay", "IME Pay", "IME", 0xFFE21D24, 0xFFA31217, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.WALLET_BADGE, listOf("ime pay", "imepay", "आइएमई पे")),
        NepalBankInfo("connect_ips", "ConnectIPS", "connectIPS", "IPS", 0xFF0B4EA2, 0xFF07346E, 0xFF60A5FA, "", BankGroup.WALLET, BankEmblemStyle.LINK_IPS, listOf("connectips", "connect ips", "nchl", "ips")),
        NepalBankInfo("fonepay", "Fonepay", "Fonepay", "FP", 0xFFC62828, 0xFF8E0000, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.QR_PAY, listOf("fonepay", "fone pay", "फोनपे")),
        NepalBankInfo("prabhu_pay", "PrabhuPAY", "PrabhuPAY", "PP", 0xFFD71920, 0xFF991015, 0xFFFFEB3B, "", BankGroup.WALLET, BankEmblemStyle.WALLET_BADGE, listOf("prabhupay", "prabhu pay")),
        NepalBankInfo("namaste_pay", "Namaste Pay", "Namaste Pay", "NP", 0xFFD32F2F, 0xFF1565C0, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.WALLET_BADGE, listOf("namaste pay", "namastepay", "ntc pay", "ndpc")),
        NepalBankInfo("nepalpay", "NepalPay QR", "NepalPay", "NPQ", 0xFFB91C1C, 0xFF1E3A8A, 0xFFFFFFFF, "", BankGroup.WALLET, BankEmblemStyle.QR_PAY, listOf("nepalpay", "nepal pay", "nepalpay qr")),
        NepalBankInfo("cellpay", "CellPay", "CellPay", "CP", 0xFF00838F, 0xFF004D40, 0xFF80DEEA, "", BankGroup.WALLET, BankEmblemStyle.WALLET_BADGE, listOf("cellpay", "cell pay")),
        NepalBankInfo("mypay", "MyPay", "MyPay", "MP", 0xFF2563EB, 0xFF1E40AF, 0xFF93C5FD, "", BankGroup.WALLET, BankEmblemStyle.WALLET_BADGE, listOf("mypay", "my pay")),
        NepalBankInfo("moru", "Moru Digital Wallet", "Moru", "MR", 0xFFD97706, 0xFFB45309, 0xFFFEF3C7, "", BankGroup.WALLET, BankEmblemStyle.WALLET_BADGE, listOf("moru")),
        NepalBankInfo("qpay", "QPay Nepal", "QPay", "QP", 0xFF0D9488, 0xFF0F766E, 0xFFCCFBF1, "", BankGroup.WALLET, BankEmblemStyle.QR_PAY, listOf("qpay", "q pay")),

        // =========================================================================
        // Central Bank & Cooperative / Custom
        // =========================================================================
        NepalBankInfo("nrb", "Nepal Rastra Bank", "NRB", "NRB", 0xFF003B73, 0xFF8B1E2E, 0xFFFFD54F, "NRBLNPKA", BankGroup.OTHER, BankEmblemStyle.HERITAGE_PILLAR, listOf("nrb", "rastra bank", "nepal rastra bank", "नेपाल राष्ट्र बैंक")),
        NepalBankInfo("custom", "Other Bank / Cooperative", "Other", "BANK", 0xFF8B1E2E, 0xFF5A111C, 0xFFFDE68A, "", BankGroup.OTHER, BankEmblemStyle.HERITAGE_PILLAR, listOf("cooperative", "sahakari", "सहकारी", "other"))
    )

    val customFallback: NepalBankInfo
        get() = all.last()

    fun popularBanks(): List<NepalBankInfo> =
        popularKeys.mapNotNull { findByKey(it) }

    fun findByKey(key: String?): NepalBankInfo? {
        if (key.isNullOrBlank()) return null
        return all.find { it.key.equals(key, ignoreCase = true) }
    }

    /**
     * Matches a typed bank name against all Nepal banks (exact name, shortName, monogram,
     * SWIFT code, legacy merged bank aliases, or longest-matching substring).
     * Returns null when no known bank matches so callers don't show a wrong bank's logo.
     */
    fun matchByName(bankName: String?): NepalBankInfo? {
        if (bankName.isNullOrBlank()) return null
        val q = bankName.trim().lowercase().replace(Regex("\\s+"), " ")
        if (q.length < 2) return null

        val known = all.filter { it.key != "custom" }

        // 1. Exact matches (name, shortName, monogram, swiftCode, or exact alias)
        known.find { bank ->
            bank.name.lowercase() == q ||
                bank.shortName.lowercase() == q ||
                (q.length >= 2 && bank.monogram.lowercase() == q) ||
                (bank.swiftCode.isNotBlank() && bank.swiftCode.lowercase() == q) ||
                bank.aliases.any { it.lowercase() == q }
        }?.let { return it }

        // 2. Longest token/alias containment (prefer longer specific matches like
        //    "nic asia laghubitta" over "nic asia", or "nepal investment" over "nepal bank")
        var bestMatch: NepalBankInfo? = null
        var bestScore = 0
        for (bank in known) {
            val candidates = buildList {
                add(bank.name.lowercase())
                add(bank.shortName.lowercase())
                addAll(bank.aliases.map { it.lowercase() })
            }
            for (cand in candidates) {
                if (cand.length < 3) continue
                val matched = q.contains(cand) || (q.length >= 4 && cand.contains(q))
                if (matched) {
                    val score = if (q.contains(cand)) cand.length * 2 else q.length
                    if (score > bestScore) {
                        bestScore = score
                        bestMatch = bank
                    }
                }
            }
        }
        return bestMatch
    }

    /**
     * Resolves a bank by explicit key first (excluding "custom" so typed names still match),
     * then falls back to intelligent name/alias matching, and finally to [customFallback].
     */
    fun findByKeyOrName(bankKey: String?, bankName: String?): NepalBankInfo {
        if (!bankKey.isNullOrBlank() && !bankKey.equals("custom", ignoreCase = true)) {
            findByKey(bankKey)?.let { return it }
        }
        matchByName(bankName)?.let { return it }
        return customFallback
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
