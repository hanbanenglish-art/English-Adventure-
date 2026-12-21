package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "languages")
data class LanguageEntity(
    @PrimaryKey val bcp47: String,
    @ColumnInfo(name = "english_name") val englishName: String,
    @ColumnInfo(name = "native_name") val nativeName: String,
    val script: String,
    @ColumnInfo(name = "text_direction") val textDirection: String,
    @ColumnInfo(name = "has_diacritics") val hasDiacritics: Boolean,
    @ColumnInfo(name = "supports_device_tts") val supportsDeviceTts: Boolean
)

@Entity(
    tableName = "learning_levels",
    indices = [Index(value = ["framework_code", "code"], unique = true)]
)
data class LearningLevelEntity(
    @PrimaryKey @ColumnInfo(name = "level_id") val levelId: String,
    @ColumnInfo(name = "framework_code") val frameworkCode: String,
    val code: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int
)

@Entity(
    tableName = "language_packs",
    foreignKeys = [
        ForeignKey(
            entity = LanguageEntity::class,
            parentColumns = ["bcp47"],
            childColumns = ["target_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["target_bcp47"]),
        Index(value = ["pack_id", "pack_type", "target_bcp47"], unique = true),
        Index(value = ["pack_id", "pack_type", "target_bcp47", "support_bcp47"], unique = true)
    ]
)
data class LanguagePackEntity(
    @PrimaryKey @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "pack_type") val packType: String, // BASE | GLOSSARY | MEDIA | PATH
    @ColumnInfo(name = "target_bcp47") val targetBcp47: String,
    @ColumnInfo(name = "support_bcp47") val supportBcp47: String? = null,
    val version: Int,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int,
    @ColumnInfo(name = "sha256") val sha256: String,
    @ColumnInfo(name = "install_state") val installState: String,
    @ColumnInfo(name = "is_demo_pack") val isDemoPack: Boolean = false,
    @ColumnInfo(name = "installed_at") val installedAt: Long
)

@Entity(
    tableName = "asset_licenses",
    foreignKeys = [
        ForeignKey(
            entity = LanguagePackEntity::class,
            parentColumns = ["pack_id"],
            childColumns = ["pack_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["pack_id"])]
)
data class AssetLicenseEntity(
    @PrimaryKey @ColumnInfo(name = "license_id") val licenseId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "asset_category") val assetCategory: String, // BOOK_TEXT_CONTENT | IMAGE | AUDIO | FONT | ICON
    @ColumnInfo(name = "asset_name") val assetName: String,
    @ColumnInfo(name = "author_creator") val authorCreator: String,
    @ColumnInfo(name = "original_source") val originalSource: String,
    @ColumnInfo(name = "download_url") val downloadUrl: String,
    @ColumnInfo(name = "license_url") val licenseUrl: String,
    @ColumnInfo(name = "license_spdx") val licenseSpdx: String,
    @ColumnInfo(name = "acquired_date") val acquiredDate: String,
    @ColumnInfo(name = "attribution_required") val attributionRequired: Boolean,
    @ColumnInfo(name = "attribution_text") val attributionText: String?,
    @ColumnInfo(name = "modifications_allowed") val modificationsAllowed: String,
    @ColumnInfo(name = "modifications_made") val modificationsMade: String?,
    @ColumnInfo(name = "share_alike_required") val shareAlikeRequired: Boolean,
    @ColumnInfo(name = "redistribution_allowed") val redistributionAllowed: String,
    @ColumnInfo(name = "commercial_use_status") val commercialUseStatus: String,
    @ColumnInfo(name = "auto_check_status") val autoCheckStatus: String, // AUTO_PASSED | INCOMPLETE | CONFLICTING
    @ColumnInfo(name = "human_decision") val humanDecision: String, // APPROVED_PRIVATE_ONLY | APPROVED_PUBLIC_COMMERCIAL | PENDING_HUMAN_REVIEW | REJECTED
    @ColumnInfo(name = "approved_sha256") val approvedSha256: String?,
    @ColumnInfo(name = "decided_by") val decidedBy: String?,
    @ColumnInfo(name = "decided_at") val decidedAt: String?
)

@Entity(
    tableName = "learning_paths",
    foreignKeys = [
        ForeignKey(
            entity = LanguageEntity::class,
            parentColumns = ["bcp47"],
            childColumns = ["learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LanguageEntity::class,
            parentColumns = ["bcp47"],
            childColumns = ["support_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["learning_bcp47"]),
        Index(value = ["support_bcp47"]),
        Index(value = ["path_id", "learning_bcp47"], unique = true),
        Index(value = ["path_id", "learning_bcp47", "support_bcp47"], unique = true)
    ]
)
data class LearningPathEntity(
    @PrimaryKey @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "learning_bcp47") val learningBcp47: String,
    @ColumnInfo(name = "support_bcp47") val supportBcp47: String,
    @ColumnInfo(name = "title_text") val titleText: String,
    @ColumnInfo(name = "required_core_skills_csv") val requiredCoreSkillsCsv: String,
    @ColumnInfo(name = "conditional_skills_csv") val conditionalSkillsCsv: String,
    @ColumnInfo(name = "is_demo_path") val isDemoPath: Boolean = false
)

@Entity(
    tableName = "learning_path_packs",
    primaryKeys = ["path_id", "pack_id"],
    foreignKeys = [
        ForeignKey(
            entity = LearningPathEntity::class,
            parentColumns = ["path_id", "learning_bcp47"],
            childColumns = ["path_id", "learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LanguagePackEntity::class,
            parentColumns = ["pack_id", "pack_type", "target_bcp47"],
            childColumns = ["pack_id", "pack_type", "learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["path_id", "learning_bcp47"]),
        Index(value = ["pack_id", "pack_type", "learning_bcp47"]),
        Index(value = ["path_id", "pack_id", "pack_type", "learning_bcp47"], unique = true)
    ]
)
data class LearningPathPackEntity(
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "pack_type") val packType: String, // BASE or MEDIA (same language)
    @ColumnInfo(name = "learning_bcp47") val learningBcp47: String
)

@Entity(
    tableName = "learning_path_glossary_packs",
    primaryKeys = ["path_id", "pack_id"],
    foreignKeys = [
        ForeignKey(
            entity = LearningPathEntity::class,
            parentColumns = ["path_id", "learning_bcp47", "support_bcp47"],
            childColumns = ["path_id", "learning_bcp47", "support_bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LanguagePackEntity::class,
            parentColumns = ["pack_id", "pack_type", "target_bcp47", "support_bcp47"],
            childColumns = ["pack_id", "pack_type", "learning_bcp47", "support_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["path_id", "learning_bcp47", "support_bcp47"]),
        Index(value = ["pack_id", "pack_type", "learning_bcp47", "support_bcp47"])
    ]
)
data class LearningPathGlossaryPackEntity(
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "pack_type") val packType: String = "GLOSSARY",
    @ColumnInfo(name = "learning_bcp47") val learningBcp47: String,
    @ColumnInfo(name = "support_bcp47") val supportBcp47: String
)

@Entity(
    tableName = "curriculum_units",
    foreignKeys = [
        ForeignKey(
            entity = LearningPathEntity::class,
            parentColumns = ["path_id", "learning_bcp47"],
            childColumns = ["path_id", "learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["path_id", "learning_bcp47"]),
        Index(value = ["unit_id", "path_id", "learning_bcp47"], unique = true)
    ]
)
data class CurriculumUnitEntity(
    @PrimaryKey @ColumnInfo(name = "unit_id") val unitId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "learning_bcp47") val learningBcp47: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
    @ColumnInfo(name = "title_text") val titleText: String,
    @ColumnInfo(name = "description_text") val descriptionText: String? = null,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true
)

@Entity(tableName = "vocab_concepts")
data class VocabConceptEntity(
    @PrimaryKey @ColumnInfo(name = "concept_id") val conceptId: String,
    @ColumnInfo(name = "domain_tag") val domainTag: String
)

@Entity(
    tableName = "image_assets",
    foreignKeys = [
        ForeignKey(
            entity = LanguagePackEntity::class,
            parentColumns = ["pack_id"],
            childColumns = ["pack_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AssetLicenseEntity::class,
            parentColumns = ["license_id"],
            childColumns = ["license_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["pack_id"]), Index(value = ["license_id"])]
)
data class ImageAssetEntity(
    @PrimaryKey @ColumnInfo(name = "image_asset_id") val imageAssetId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "drawable_res_name") val drawableResName: String,
    @ColumnInfo(name = "license_id") val licenseId: String
)

@Entity(
    tableName = "vocab_lexemes",
    foreignKeys = [
        ForeignKey(
            entity = LanguagePackEntity::class,
            parentColumns = ["pack_id", "pack_type", "target_bcp47"],
            childColumns = ["pack_id", "base_pack_type", "bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["pack_id", "base_pack_type", "bcp47"]),
        Index(value = ["lexeme_id", "pack_id", "bcp47"], unique = true),
        Index(value = ["bcp47", "plain_search_form"])
    ]
)
data class VocabLexemeEntity(
    @PrimaryKey @ColumnInfo(name = "lexeme_id") val lexemeId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "base_pack_type") val basePackType: String = "BASE",
    val bcp47: String,
    @ColumnInfo(name = "surface_form") val surfaceForm: String,
    @ColumnInfo(name = "plain_search_form") val plainSearchForm: String,
    @ColumnInfo(name = "part_of_speech") val partOfSpeech: String,
    val ipa: String? = null,
    @ColumnInfo(name = "arabic_pronunciation") val arabicPronunciation: String? = null,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true
)

@Entity(
    tableName = "lexeme_senses",
    foreignKeys = [
        ForeignKey(
            entity = VocabLexemeEntity::class,
            parentColumns = ["lexeme_id", "pack_id", "bcp47"],
            childColumns = ["lexeme_id", "pack_id", "bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = VocabConceptEntity::class,
            parentColumns = ["concept_id"],
            childColumns = ["concept_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ImageAssetEntity::class,
            parentColumns = ["image_asset_id"],
            childColumns = ["image_asset_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["lexeme_id", "pack_id", "bcp47"]),
        Index(value = ["concept_id"]),
        Index(value = ["image_asset_id"]),
        Index(value = ["sense_id", "bcp47"], unique = true),
        Index(value = ["sense_id", "pack_id", "bcp47"], unique = true)
    ]
)
data class LexemeSenseEntity(
    @PrimaryKey @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "lexeme_id") val lexemeId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    val bcp47: String,
    @ColumnInfo(name = "concept_id") val conceptId: String?,
    @ColumnInfo(name = "domain_tag") val domainTag: String,
    @ColumnInfo(name = "context_label_ar") val contextLabelAr: String,
    @ColumnInfo(name = "target_definition") val targetDefinition: String,
    @ColumnInfo(name = "image_asset_id") val imageAssetId: String?,
    @ColumnInfo(name = "sense_order") val senseOrder: Int,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true
)

@Entity(
    tableName = "unit_vocabulary_refs",
    primaryKeys = ["unit_id", "sense_id"],
    foreignKeys = [
        ForeignKey(
            entity = CurriculumUnitEntity::class,
            parentColumns = ["unit_id", "path_id", "learning_bcp47"],
            childColumns = ["unit_id", "path_id", "learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LearningPathPackEntity::class,
            parentColumns = ["path_id", "pack_id", "pack_type", "learning_bcp47"],
            childColumns = ["path_id", "pack_id", "base_pack_type", "learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LexemeSenseEntity::class,
            parentColumns = ["sense_id", "pack_id", "bcp47"],
            childColumns = ["sense_id", "pack_id", "learning_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["unit_id", "path_id", "learning_bcp47"]),
        Index(value = ["path_id", "pack_id", "base_pack_type", "learning_bcp47"]),
        Index(value = ["sense_id", "pack_id", "learning_bcp47"])
    ]
)
data class UnitVocabularyRefEntity(
    @ColumnInfo(name = "unit_id") val unitId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "base_pack_type") val basePackType: String = "BASE",
    @ColumnInfo(name = "learning_bcp47") val learningBcp47: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
    @ColumnInfo(name = "is_core") val isCore: Boolean = true
)

@Entity(
    tableName = "sense_translations",
    foreignKeys = [
        ForeignKey(
            entity = LexemeSenseEntity::class,
            parentColumns = ["sense_id", "bcp47"],
            childColumns = ["sense_id", "target_bcp47"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LanguagePackEntity::class,
            parentColumns = ["pack_id", "pack_type", "target_bcp47", "support_bcp47"],
            childColumns = ["pack_id", "pack_type", "target_bcp47", "support_bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["sense_id", "target_bcp47"]),
        Index(value = ["pack_id", "pack_type", "target_bcp47", "support_bcp47"]),
        Index(value = ["sense_id", "support_bcp47", "is_accepted_answer", "normalized_text"])
    ]
)
data class SenseTranslationEntity(
    @PrimaryKey @ColumnInfo(name = "translation_id") val translationId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "pack_type") val packType: String = "GLOSSARY",
    @ColumnInfo(name = "target_bcp47") val targetBcp47: String,
    @ColumnInfo(name = "support_bcp47") val supportBcp47: String,
    @ColumnInfo(name = "translation_text") val translationText: String,
    @ColumnInfo(name = "normalized_text") val normalizedText: String,
    @ColumnInfo(name = "is_primary") val isPrimary: Boolean,
    @ColumnInfo(name = "is_accepted_answer") val isAcceptedAnswer: Boolean
)

@Entity(
    tableName = "example_sentences",
    foreignKeys = [
        ForeignKey(
            entity = LexemeSenseEntity::class,
            parentColumns = ["sense_id", "pack_id", "bcp47"],
            childColumns = ["sense_id", "pack_id", "bcp47"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["sense_id", "pack_id", "bcp47"])]
)
data class ExampleSentenceEntity(
    @PrimaryKey @ColumnInfo(name = "example_id") val exampleId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    val bcp47: String,
    @ColumnInfo(name = "sentence_text") val sentenceText: String,
    @ColumnInfo(name = "arabic_pronunciation") val arabicPronunciation: String? = null,
    @ColumnInfo(name = "support_translation_ar") val supportTranslationAr: String
)
