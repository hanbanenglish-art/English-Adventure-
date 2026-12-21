package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class UnitSenseRow(
    val unitId: String,
    val unitTitleAr: String,
    val unitOrderIndex: Int,
    val pathId: String,
    val packId: String,
    val senseId: String,
    val lexemeId: String,
    val bcp47: String,
    val surfaceForm: String,
    val partOfSpeech: String,
    val ipa: String?,
    val arabicPronunciation: String?,
    val domainTag: String,
    val contextLabelAr: String,
    val targetDefinition: String,
    val drawableResName: String?,
    val orderIndex: Int
)

@Dao
interface EnglishAdventureDao {

    // Seed / Pack inserts
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLanguage(entity: LanguageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLevel(entity: LearningLevelEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPack(entity: LanguagePackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssetLicense(entity: AssetLicenseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPath(entity: LearningPathEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPathPack(entity: LearningPathPackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPathGlossaryPack(entity: LearningPathGlossaryPackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnit(entity: CurriculumUnitEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConcept(entity: VocabConceptEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImageAsset(entity: ImageAssetEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLexeme(entity: VocabLexemeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSense(entity: LexemeSenseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnitVocabRef(entity: UnitVocabularyRefEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTranslation(entity: SenseTranslationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExample(entity: ExampleSentenceEntity)

    // Batch inserts for fast transactional content-pack imports
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnits(entities: List<CurriculumUnitEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConcepts(entities: List<VocabConceptEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLexemes(entities: List<VocabLexemeEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSenses(entities: List<LexemeSenseEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnitVocabRefs(entities: List<UnitVocabularyRefEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTranslations(entities: List<SenseTranslationEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExamples(entities: List<ExampleSentenceEntity>)

    // Strict insert methods (ABORT on FK violations — used in tests & PackImporter)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUnitVocabRefStrict(entity: UnitVocabularyRefEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTranslationStrict(entity: SenseTranslationEntity)

    // Profile & settings
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLocalProfile(entity: LocalProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUserSettings(entity: UserSettingsEntity)

    @Query("SELECT * FROM user_settings WHERE local_profile_id = :profileId LIMIT 1")
    suspend fun getUserSettings(profileId: String): UserSettingsEntity?

    @Query("UPDATE user_settings SET next_device_seq = :nextSeq, updated_at = :updatedAt WHERE local_profile_id = :profileId")
    suspend fun updateNextDeviceSeq(profileId: String, nextSeq: Long, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM learning_paths")
    suspend fun countPaths(): Int

    @Query("SELECT COUNT(*) FROM learning_paths WHERE path_id = :pathId")
    suspend fun countPathById(pathId: String): Int

    @Query("SELECT COUNT(*) FROM unit_vocabulary_refs WHERE path_id = :pathId")
    suspend fun countVocabRefsInPath(pathId: String): Int

    @Query("SELECT * FROM curriculum_units WHERE path_id = :pathId AND is_active = 1 ORDER BY order_index ASC")
    fun observeUnits(pathId: String): Flow<List<CurriculumUnitEntity>>

    // Scoped path vocabulary queries
    @Query(
        """
        SELECT r.unit_id AS unitId, u.title_text AS unitTitleAr, u.order_index AS unitOrderIndex,
               r.path_id AS pathId, r.pack_id AS packId,
               s.sense_id AS senseId, s.lexeme_id AS lexemeId, s.bcp47 AS bcp47,
               l.surface_form AS surfaceForm, l.part_of_speech AS partOfSpeech,
               l.ipa AS ipa, l.arabic_pronunciation AS arabicPronunciation,
               s.domain_tag AS domainTag, s.context_label_ar AS contextLabelAr,
               s.target_definition AS targetDefinition, img.drawable_res_name AS drawableResName,
               r.order_index AS orderIndex
        FROM unit_vocabulary_refs r
        INNER JOIN curriculum_units u ON u.unit_id = r.unit_id
        INNER JOIN lexeme_senses s ON s.sense_id = r.sense_id
        INNER JOIN vocab_lexemes l ON l.lexeme_id = s.lexeme_id
        LEFT JOIN image_assets img ON img.image_asset_id = s.image_asset_id
        WHERE r.path_id = :pathId AND s.is_active = 1
        ORDER BY r.order_index ASC
        """
    )
    fun observeUnitSenses(pathId: String): Flow<List<UnitSenseRow>>

    @Query(
        """
        SELECT t.* FROM sense_translations t
        INNER JOIN learning_path_glossary_packs gp
            ON gp.pack_id = t.pack_id
           AND gp.learning_bcp47 = t.target_bcp47
           AND gp.support_bcp47 = t.support_bcp47
        WHERE gp.path_id = :pathId
        """
    )
    fun observeTranslationsForPath(pathId: String): Flow<List<SenseTranslationEntity>>

    @Query(
        """
        SELECT t.* FROM sense_translations t
        INNER JOIN learning_path_glossary_packs gp
            ON gp.pack_id = t.pack_id
           AND gp.learning_bcp47 = t.target_bcp47
           AND gp.support_bcp47 = t.support_bcp47
        WHERE gp.path_id = :pathId AND t.sense_id = :senseId
        ORDER BY t.is_primary DESC, t.translation_id ASC
        """
    )
    suspend fun getTranslationsForSenseInPath(pathId: String, senseId: String): List<SenseTranslationEntity>

    @Query(
        """
        SELECT t.* FROM sense_translations t
        INNER JOIN lexeme_senses s ON s.sense_id = t.sense_id
        INNER JOIN learning_path_glossary_packs gp
            ON gp.pack_id = t.pack_id
           AND gp.learning_bcp47 = t.target_bcp47
           AND gp.support_bcp47 = t.support_bcp47
        WHERE gp.path_id = :pathId AND s.lexeme_id = :lexemeId AND s.sense_id != :excludeSenseId
        """
    )
    suspend fun getOtherSenseTranslationsForLexeme(
        pathId: String,
        lexemeId: String,
        excludeSenseId: String
    ): List<SenseTranslationEntity>

    @Query("SELECT * FROM example_sentences WHERE sense_id = :senseId")
    fun observeExamplesForSense(senseId: String): Flow<List<ExampleSentenceEntity>>

    @Query("SELECT * FROM example_sentences")
    fun observeAllExamples(): Flow<List<ExampleSentenceEntity>>

    // Progress & SRS persistence (use @Upsert so updates never trigger DELETE+RESTRICT FK failures)
    @Upsert
    suspend fun upsertWordProfile(entity: WordLearningProfileEntity)

    @Upsert
    suspend fun upsertSkillState(entity: SkillMasteryStateEntity)

    @Upsert
    suspend fun upsertSrsSchedule(entity: SrsScheduleStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReviewEvent(entity: ReviewEventEntity): Long

    @Upsert
    suspend fun upsertBurstAudit(entity: SrsBurstAuditEntity)

    @Query("DELETE FROM srs_burst_audit WHERE local_profile_id = :profileId AND path_id = :pathId AND sense_id = :senseId AND schedule_group = :scheduleGroup")
    suspend fun clearBurstAuditForGroup(profileId: String, pathId: String, senseId: String, scheduleGroup: String)

    @Query(
        """
        SELECT * FROM review_events
        WHERE local_profile_id = :profileId AND path_id = :pathId AND sense_id = :senseId
        ORDER BY effective_reviewed_at_ms ASC, origin_device_seq ASC
        """
    )
    suspend fun getEventsForSense(profileId: String, pathId: String, senseId: String): List<ReviewEventEntity>

    @Query("SELECT * FROM review_events WHERE local_profile_id = :profileId ORDER BY effective_reviewed_at_ms DESC LIMIT 25")
    fun observeRecentReviews(profileId: String): Flow<List<ReviewEventEntity>>

    @Query("SELECT * FROM word_learning_profiles WHERE local_profile_id = :profileId AND path_id = :pathId")
    fun observeWordProfiles(profileId: String, pathId: String): Flow<List<WordLearningProfileEntity>>

    @Query("SELECT * FROM word_learning_profiles WHERE local_profile_id = :profileId AND path_id = :pathId AND sense_id = :senseId LIMIT 1")
    suspend fun getWordProfile(profileId: String, pathId: String, senseId: String): WordLearningProfileEntity?

    @Query("SELECT * FROM skill_mastery_states WHERE local_profile_id = :profileId AND path_id = :pathId")
    fun observeSkillStates(profileId: String, pathId: String): Flow<List<SkillMasteryStateEntity>>

    @Query("SELECT * FROM skill_mastery_states WHERE local_profile_id = :profileId AND path_id = :pathId AND sense_id = :senseId")
    suspend fun getSkillStatesForSense(profileId: String, pathId: String, senseId: String): List<SkillMasteryStateEntity>

    @Query("SELECT * FROM srs_schedule_states WHERE local_profile_id = :profileId AND path_id = :pathId")
    fun observeSrsSchedules(profileId: String, pathId: String): Flow<List<SrsScheduleStateEntity>>

    @Query("SELECT * FROM srs_schedule_states WHERE local_profile_id = :profileId AND path_id = :pathId AND sense_id = :senseId")
    suspend fun getSrsSchedulesForSense(profileId: String, pathId: String, senseId: String): List<SrsScheduleStateEntity>

    @Query("UPDATE review_events SET effective_reviewed_at_ms = :newTime WHERE event_id = :eventId")
    suspend fun attemptMutateFrozenEventTime(eventId: String, newTime: Long)
}
