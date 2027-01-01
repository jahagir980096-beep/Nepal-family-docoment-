package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "family_members")
data class FamilyMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val profilePhotoPath: String? = null,
    val relationship: String,
    val dobAdIso: String? = null,
    val dobBsIso: String? = null,
    val dobInputMode: String = "BS", // "BS" or "AD"
    val gender: String = "Male",
    val address: String = "",
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "document_categories")
data class DocumentCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val nameEn: String,
    val nameNe: String,
    val iconKey: String = "description",
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FamilyMemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("memberId"), Index("categoryId")]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long? = null,
    val categoryId: Long,
    val name: String,
    val documentNumber: String = "",
    val issueDateAdIso: String? = null,
    val issueDateBsIso: String? = null,
    val expiryDateAdIso: String? = null,
    val expiryDateBsIso: String? = null,
    val issuingAuthority: String = "",
    val frontImagePath: String? = null,
    val backImagePath: String? = null,
    val pdfPath: String? = null,
    val ocrText: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "important_dates")
data class ImportantDateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateAdIso: String,
    val dateBsIso: String? = null,
    val note: String = "",
    val isYearlyRecurring: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

object DefaultCategories {
    val seed: List<DocumentCategoryEntity> = listOf(
        DocumentCategoryEntity(key = "citizenship", nameEn = "Nepali Citizenship Certificate", nameNe = "नेपाली नागरिकता प्रमाणपत्र", iconKey = "badge", sortOrder = 1),
        DocumentCategoryEntity(key = "national_id", nameEn = "National Identity Card", nameNe = "राष्ट्रिय परिचयपत्र", iconKey = "fingerprint", sortOrder = 2),
        DocumentCategoryEntity(key = "passport", nameEn = "Passport", nameNe = "राहदानी (Passport)", iconKey = "flight", sortOrder = 3),
        DocumentCategoryEntity(key = "birth_cert", nameEn = "Birth Registration Certificate", nameNe = "जन्म दर्ता प्रमाणपत्र", iconKey = "child_care", sortOrder = 4),
        DocumentCategoryEntity(key = "marriage_cert", nameEn = "Marriage Certificate", nameNe = "विवाह दर्ता प्रमाणपत्र", iconKey = "favorite", sortOrder = 5),
        DocumentCategoryEntity(key = "driving_license", nameEn = "Driving License", nameNe = "सवारी चालक अनुमतिपत्र", iconKey = "directions_car", sortOrder = 6),
        DocumentCategoryEntity(key = "pan_card", nameEn = "PAN Card", nameNe = "पान कार्ड (PAN)", iconKey = "credit_card", sortOrder = 7),
        DocumentCategoryEntity(key = "voter_id", nameEn = "Voter ID Card", nameNe = "मतदाता परिचयपत्र", iconKey = "how_to_vote", sortOrder = 8),
        DocumentCategoryEntity(key = "visa", nameEn = "Visa", nameNe = "भिसा (Visa)", iconKey = "public", sortOrder = 9),
        DocumentCategoryEntity(key = "work_permit", nameEn = "Work Permit", nameNe = "श्रम स्वीकृति", iconKey = "work", sortOrder = 10),
        DocumentCategoryEntity(key = "residence_permit", nameEn = "Residence Permit", nameNe = "बसोबास अनुमतिपत्र", iconKey = "home_work", sortOrder = 11),
        DocumentCategoryEntity(key = "educational", nameEn = "Educational Certificates", nameNe = "शैक्षिक प्रमाणपत्र", iconKey = "school", sortOrder = 12),
        DocumentCategoryEntity(key = "marksheet", nameEn = "Academic Mark Sheets", nameNe = "लब्धाङ्कपत्र (Mark Sheet)", iconKey = "grading", sortOrder = 13),
        DocumentCategoryEntity(key = "medical", nameEn = "Medical Documents", nameNe = "स्वास्थ्य कागजात", iconKey = "medical_services", sortOrder = 14),
        DocumentCategoryEntity(key = "insurance", nameEn = "Insurance Documents", nameNe = "बीमा कागजात", iconKey = "verified_user", sortOrder = 15),
        DocumentCategoryEntity(key = "lalpurja", nameEn = "Land Ownership Certificate (Lalpurja)", nameNe = "जग्गाधनी प्रमाणपुर्जा (लालपुर्जा)", iconKey = "landscape", sortOrder = 16),
        DocumentCategoryEntity(key = "bank", nameEn = "Bank Documents", nameNe = "बैंक कागजात", iconKey = "account_balance", sortOrder = 17),
        DocumentCategoryEntity(key = "other", nameEn = "Other Documents", nameNe = "अन्य कागजात", iconKey = "folder", sortOrder = 18),
    )
}
