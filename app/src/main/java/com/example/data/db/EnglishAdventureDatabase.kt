package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LanguageEntity::class,
        LearningLevelEntity::class,
        LanguagePackEntity::class,
        AssetLicenseEntity::class,
        LearningPathEntity::class,
        LearningPathPackEntity::class,
        LearningPathGlossaryPackEntity::class,
        CurriculumUnitEntity::class,
        VocabConceptEntity::class,
        ImageAssetEntity::class,
        VocabLexemeEntity::class,
        LexemeSenseEntity::class,
        UnitVocabularyRefEntity::class,
        SenseTranslationEntity::class,
        ExampleSentenceEntity::class,
        LocalProfileEntity::class,
        UserSettingsEntity::class,
        WordLearningProfileEntity::class,
        SkillMasteryStateEntity::class,
        SrsScheduleStateEntity::class,
        ReviewEventEntity::class,
        SrsBurstAuditEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class EnglishAdventureDatabase : RoomDatabase() {
    abstract fun dao(): EnglishAdventureDao

    companion object {
        const val DB_NAME = "english_adventure.db"

        @Volatile
        private var INSTANCE: EnglishAdventureDatabase? = null

        fun getInstance(context: Context): EnglishAdventureDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocab_lexemes ADD COLUMN arabic_pronunciation TEXT")
                db.execSQL("ALTER TABLE example_sentences ADD COLUMN arabic_pronunciation TEXT")
                installIntegrityTriggers(db)
            }
        }

        private fun buildDatabase(context: Context): EnglishAdventureDatabase =
            Room.databaseBuilder(context, EnglishAdventureDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .addCallback(IntegrityCallback)
                .build()

        val IntegrityCallback = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                if (!db.inTransaction()) {
                    db.execSQL("PRAGMA foreign_keys = ON;")
                }
            }

            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                installIntegrityTriggers(db)
            }
        }

        /**
         * Installs CHECK-equivalent and immutability triggers enforcing Revision 0.4 invariants
         * directly inside SQLite.
         */
        fun installIntegrityTriggers(db: SupportSQLiteDatabase) {
            // 1. Validate language_packs pack_type rules for BASE, GLOSSARY, MEDIA, PATH
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_validate_pack_insert
                BEFORE INSERT ON language_packs
                BEGIN
                    SELECT CASE
                        WHEN NEW.pack_type = 'BASE' AND (NEW.support_bcp47 IS NOT NULL OR NEW.target_bcp47 = 'und')
                            THEN RAISE(ABORT, 'BASE pack must have NULL support_bcp47 and concrete target_bcp47')
                        WHEN NEW.pack_type = 'GLOSSARY' AND (NEW.support_bcp47 IS NULL OR NEW.support_bcp47 = NEW.target_bcp47 OR NEW.target_bcp47 = 'und' OR NEW.support_bcp47 = 'und')
                            THEN RAISE(ABORT, 'GLOSSARY pack requires distinct concrete target_bcp47 and support_bcp47')
                        WHEN NEW.pack_type = 'MEDIA' AND NEW.support_bcp47 IS NOT NULL
                            THEN RAISE(ABORT, 'MEDIA pack must have NULL support_bcp47')
                        WHEN NEW.pack_type = 'PATH' AND (NEW.support_bcp47 IS NULL OR NEW.support_bcp47 = NEW.target_bcp47)
                            THEN RAISE(ABORT, 'PATH pack requires distinct target_bcp47 and support_bcp47')
                        WHEN NEW.pack_type NOT IN ('BASE', 'GLOSSARY', 'MEDIA', 'PATH')
                            THEN RAISE(ABORT, 'Unsupported pack_type')
                    END;
                END;
                """.trimIndent()
            )

            // 2. Enforce unit_vocabulary_refs uses BASE packs only
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_unit_vocab_base_only
                BEFORE INSERT ON unit_vocabulary_refs
                WHEN NEW.base_pack_type <> 'BASE'
                BEGIN
                    SELECT RAISE(ABORT, 'unit_vocabulary_refs must reference BASE pack only');
                END;
                """.trimIndent()
            )

            // 3. Enforce sense_translations uses GLOSSARY packs only
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_translation_glossary_only
                BEFORE INSERT ON sense_translations
                WHEN NEW.pack_type <> 'GLOSSARY'
                BEGIN
                    SELECT RAISE(ABORT, 'sense_translations must reference GLOSSARY pack only');
                END;
                """.trimIndent()
            )

            // 4. Freeze review_events immutable timing & identity columns once stored
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_freeze_review_events_update
                BEFORE UPDATE ON review_events
                WHEN OLD.is_frozen = 1 AND (
                    NEW.effective_reviewed_at_ms <> OLD.effective_reviewed_at_ms OR
                    NEW.raw_client_wall_time_ms <> OLD.raw_client_wall_time_ms OR
                    NEW.origin_device_id <> OLD.origin_device_id OR
                    NEW.origin_device_seq <> OLD.origin_device_seq
                )
                BEGIN
                    SELECT RAISE(ABORT, 'Frozen review_events timing/identity columns cannot be mutated');
                END;
                """.trimIndent()
            )

            // 5. Protect immutable language/pack identity columns on lexeme_senses
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_immutable_sense_identity
                BEFORE UPDATE ON lexeme_senses
                WHEN NEW.lexeme_id <> OLD.lexeme_id OR NEW.pack_id <> OLD.pack_id OR NEW.bcp47 <> OLD.bcp47
                BEGIN
                    SELECT RAISE(ABORT, 'Immutable lexeme_senses identity columns cannot be modified');
                END;
                """.trimIndent()
            )
        }
    }
}
