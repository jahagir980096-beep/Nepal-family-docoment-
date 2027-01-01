package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    // Family Members
    @Query("SELECT * FROM family_members ORDER BY fullName COLLATE NOCASE ASC")
    fun observeMembers(): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members ORDER BY fullName COLLATE NOCASE ASC")
    suspend fun getAllMembersOnce(): List<FamilyMemberEntity>

    @Query("SELECT * FROM family_members WHERE id = :id")
    suspend fun getMemberById(id: Long): FamilyMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: FamilyMemberEntity): Long

    @Update
    suspend fun updateMember(member: FamilyMemberEntity)

    @Delete
    suspend fun deleteMember(member: FamilyMemberEntity)

    // Categories
    @Query("SELECT * FROM document_categories ORDER BY sortOrder ASC, nameEn ASC")
    fun observeCategories(): Flow<List<DocumentCategoryEntity>>

    @Query("SELECT * FROM document_categories ORDER BY sortOrder ASC, nameEn ASC")
    suspend fun getAllCategoriesOnce(): List<DocumentCategoryEntity>

    @Query("SELECT COUNT(*) FROM document_categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: DocumentCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<DocumentCategoryEntity>)

    @Delete
    suspend fun deleteCategory(category: DocumentCategoryEntity)

    // Documents
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    suspend fun getAllDocumentsOnce(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getDocumentById(id: Long): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: DocumentEntity): Long

    @Update
    suspend fun updateDocument(doc: DocumentEntity)

    @Delete
    suspend fun deleteDocument(doc: DocumentEntity)

    @Query("UPDATE documents SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun remapDocumentCategory(oldCategoryId: Long, newCategoryId: Long)

    // Important Dates
    @Query("SELECT * FROM important_dates ORDER BY dateAdIso ASC")
    fun observeImportantDates(): Flow<List<ImportantDateEntity>>

    @Query("SELECT * FROM important_dates ORDER BY dateAdIso ASC")
    suspend fun getAllImportantDatesOnce(): List<ImportantDateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportantDate(date: ImportantDateEntity): Long

    @Delete
    suspend fun deleteImportantDate(date: ImportantDateEntity)

    // Restore helpers (used inside a transaction)
    @Query("DELETE FROM documents")
    suspend fun clearDocuments()

    @Query("DELETE FROM family_members")
    suspend fun clearMembers()

    @Query("DELETE FROM important_dates")
    suspend fun clearImportantDates()

    @Query("DELETE FROM document_categories WHERE isCustom = 1")
    suspend fun clearCustomCategories()
}
