package com.example.data.seed

import com.example.data.db.AssetLicenseEntity
import com.example.data.db.CurriculumUnitEntity
import com.example.data.db.EnglishAdventureDao
import com.example.data.db.ExampleSentenceEntity
import com.example.data.db.ImageAssetEntity
import com.example.data.db.LanguageEntity
import com.example.data.db.LanguagePackEntity
import com.example.data.db.LearningLevelEntity
import com.example.data.db.LearningPathEntity
import com.example.data.db.LearningPathGlossaryPackEntity
import com.example.data.db.LearningPathPackEntity
import com.example.data.db.LexemeSenseEntity
import com.example.data.db.LocalProfileEntity
import com.example.data.db.SenseTranslationEntity
import com.example.data.db.UnitVocabularyRefEntity
import com.example.data.db.UserSettingsEntity
import com.example.data.db.VocabConceptEntity
import com.example.data.db.VocabLexemeEntity
import com.englishadventure.domain.grading.TextNormalizer

/**
 * Bundled ARCHITECTURE DEMO pack used solely to exercise and verify the complete offline
 * Phase 1 learning loop (word + image + meaning + polysemy + recall grading + Room + SM-2).
 *
 * IMPORTANT: These records are NOT extracted from the book «الإنجليزية من الصفر».
 */
object DemoArchitecturePack {

    const val DEFAULT_PROFILE_ID = "local_default_profile"
    const val DEMO_PATH_ID = "demo_path_en_ar_phase1"
    const val DEMO_UNIT_ID = "demo_unit_01"
    const val DEMO_BASE_PACK_ID = "demo_base_en"
    const val DEMO_GLOSSARY_PACK_ID = "demo_gloss_en_ar"
    const val DEMO_MEDIA_PACK_ID = "demo_media_und"
    const val DEMO_PATH_PACK_ID = "demo_path_pack_en_ar"

    suspend fun seedIfEmpty(dao: EnglishAdventureDao, nowMs: Long = System.currentTimeMillis()) {
        if (dao.countPaths() > 0) return

        // Languages
        dao.insertLanguage(LanguageEntity("und", "Undetermined", "Undetermined", "Zyyy", "LTR", false, false))
        dao.insertLanguage(LanguageEntity("en", "English", "English", "Latn", "LTR", false, true))
        dao.insertLanguage(LanguageEntity("ar", "Arabic", "العربية", "Arab", "RTL", true, true))

        // Level
        dao.insertLevel(LearningLevelEntity("cefr_a1", "CEFR", "A1", 1))

        // Local guest profile & settings
        dao.insertLocalProfile(LocalProfileEntity(DEFAULT_PROFILE_ID, "متعلّم محلي", true, nowMs))
        dao.insertUserSettings(UserSettingsEntity(DEFAULT_PROFILE_ID, "ar", DEMO_PATH_ID, 10, 1L, nowMs))

        // 4 distinct content packs
        dao.insertPack(
            LanguagePackEntity(
                packId = DEMO_BASE_PACK_ID,
                packType = "BASE",
                targetBcp47 = "en",
                supportBcp47 = null,
                version = 1,
                schemaVersion = 1,
                sha256 = "demo-base-en-v1",
                installState = "INSTALLED",
                isDemoPack = true,
                installedAt = nowMs
            )
        )
        dao.insertPack(
            LanguagePackEntity(
                packId = DEMO_GLOSSARY_PACK_ID,
                packType = "GLOSSARY",
                targetBcp47 = "en",
                supportBcp47 = "ar",
                version = 1,
                schemaVersion = 1,
                sha256 = "demo-gloss-en-ar-v1",
                installState = "INSTALLED",
                isDemoPack = true,
                installedAt = nowMs
            )
        )
        dao.insertPack(
            LanguagePackEntity(
                packId = DEMO_MEDIA_PACK_ID,
                packType = "MEDIA",
                targetBcp47 = "und",
                supportBcp47 = null,
                version = 1,
                schemaVersion = 1,
                sha256 = "demo-media-und-v1",
                installState = "INSTALLED",
                isDemoPack = true,
                installedAt = nowMs
            )
        )
        dao.insertPack(
            LanguagePackEntity(
                packId = DEMO_PATH_PACK_ID,
                packType = "PATH",
                targetBcp47 = "en",
                supportBcp47 = "ar",
                version = 1,
                schemaVersion = 1,
                sha256 = "demo-path-en-ar-v1",
                installState = "INSTALLED",
                isDemoPack = true,
                installedAt = nowMs
            )
        )

        // Separated asset licenses (matches ASSETS_LICENSES.md)
        dao.insertAssetLicense(
            AssetLicenseEntity(
                licenseId = "IMG_DEMO_BANK_FINANCE",
                packId = DEMO_MEDIA_PACK_ID,
                assetCategory = "IMAGE",
                assetName = "img_demo_bank_finance_1797827356374.jpg",
                authorCreator = "Generated demo illustration",
                originalSource = "Local res/drawable",
                downloadUrl = "local://drawable/img_demo_bank_finance_1797827356374",
                licenseUrl = "local://assets_licenses",
                licenseSpdx = "PROJECT-DEMO",
                acquiredDate = "2026-12-20",
                attributionRequired = false,
                attributionText = null,
                modificationsAllowed = "ALLOWED",
                modificationsMade = null,
                shareAlikeRequired = false,
                redistributionAllowed = "ALLOWED",
                commercialUseStatus = "UNKNOWN",
                autoCheckStatus = "AUTO_PASSED",
                humanDecision = "APPROVED_PRIVATE_ONLY",
                approvedSha256 = "demo-img-bank-finance",
                decidedBy = "project_setup",
                decidedAt = "2026-12-20"
            )
        )
        dao.insertAssetLicense(
            AssetLicenseEntity(
                licenseId = "IMG_DEMO_BANK_RIVER",
                packId = DEMO_MEDIA_PACK_ID,
                assetCategory = "IMAGE",
                assetName = "img_demo_bank_river_1797827356872.jpg",
                authorCreator = "Generated demo illustration",
                originalSource = "Local res/drawable",
                downloadUrl = "local://drawable/img_demo_bank_river_1797827356872",
                licenseUrl = "local://assets_licenses",
                licenseSpdx = "PROJECT-DEMO",
                acquiredDate = "2026-12-20",
                attributionRequired = false,
                attributionText = null,
                modificationsAllowed = "ALLOWED",
                modificationsMade = null,
                shareAlikeRequired = false,
                redistributionAllowed = "ALLOWED",
                commercialUseStatus = "UNKNOWN",
                autoCheckStatus = "AUTO_PASSED",
                humanDecision = "APPROVED_PRIVATE_ONLY",
                approvedSha256 = "demo-img-bank-river",
                decidedBy = "project_setup",
                decidedAt = "2026-12-20"
            )
        )
        dao.insertAssetLicense(
            AssetLicenseEntity(
                licenseId = "IMG_DEMO_WATER_GLASS",
                packId = DEMO_MEDIA_PACK_ID,
                assetCategory = "IMAGE",
                assetName = "img_demo_water_glass_1797827358396.jpg",
                authorCreator = "Generated demo illustration",
                originalSource = "Local res/drawable",
                downloadUrl = "local://drawable/img_demo_water_glass_1797827358396",
                licenseUrl = "local://assets_licenses",
                licenseSpdx = "PROJECT-DEMO",
                acquiredDate = "2026-12-20",
                attributionRequired = false,
                attributionText = null,
                modificationsAllowed = "ALLOWED",
                modificationsMade = null,
                shareAlikeRequired = false,
                redistributionAllowed = "ALLOWED",
                commercialUseStatus = "UNKNOWN",
                autoCheckStatus = "AUTO_PASSED",
                humanDecision = "APPROVED_PRIVATE_ONLY",
                approvedSha256 = "demo-img-water-glass",
                decidedBy = "project_setup",
                decidedAt = "2026-12-20"
            )
        )

        // Path & pack bindings
        dao.insertPath(
            LearningPathEntity(
                pathId = DEMO_PATH_ID,
                packId = DEMO_PATH_PACK_ID,
                learningBcp47 = "en",
                supportBcp47 = "ar",
                titleText = "عينة اختبار معماري (إنجليزية ← عربية)",
                requiredCoreSkillsCsv = "VISUAL_RECOGNITION,MEANING,RECALL",
                conditionalSkillsCsv = "LISTENING",
                isDemoPath = true
            )
        )
        dao.insertPathPack(LearningPathPackEntity(DEMO_PATH_ID, DEMO_BASE_PACK_ID, "BASE", "en"))
        dao.insertPathGlossaryPack(
            LearningPathGlossaryPackEntity(DEMO_PATH_ID, DEMO_GLOSSARY_PACK_ID, "GLOSSARY", "en", "ar")
        )

        dao.insertUnit(
            CurriculumUnitEntity(
                unitId = DEMO_UNIT_ID,
                pathId = DEMO_PATH_ID,
                learningBcp47 = "en",
                orderIndex = 1,
                titleText = "الوحدة التجريبية — تعدد المعاني والأساسيات",
                descriptionText = "توضح هذه العينة فصل المعاني والصور داخل قاعدة Room المحلية."
            )
        )

        // Concepts & Images
        dao.insertConcept(VocabConceptEntity("concept_bank_finance", "finance"))
        dao.insertConcept(VocabConceptEntity("concept_bank_river", "nature"))
        dao.insertConcept(VocabConceptEntity("concept_water_drink", "daily"))

        dao.insertImageAsset(ImageAssetEntity("img_bank_finance", DEMO_MEDIA_PACK_ID, "img_demo_bank_finance_1797827356374", "IMG_DEMO_BANK_FINANCE"))
        dao.insertImageAsset(ImageAssetEntity("img_bank_river", DEMO_MEDIA_PACK_ID, "img_demo_bank_river_1797827356872", "IMG_DEMO_BANK_RIVER"))
        dao.insertImageAsset(ImageAssetEntity("img_water_glass", DEMO_MEDIA_PACK_ID, "img_demo_water_glass_1797827358396", "IMG_DEMO_WATER_GLASS"))

        // Lexemes (note: "bank" appears ONCE as a lexeme, TWICE as distinct senses!)
        dao.insertLexeme(VocabLexemeEntity("lex_en_bank", DEMO_BASE_PACK_ID, "BASE", "en", "bank", "bank", "noun", "/bæŋk/"))
        dao.insertLexeme(VocabLexemeEntity("lex_en_water", DEMO_BASE_PACK_ID, "BASE", "en", "water", "water", "noun", "/ˈwɔː.tər/"))

        // Senses
        dao.insertSense(
            LexemeSenseEntity(
                senseId = "sense_bank_finance",
                lexemeId = "lex_en_bank",
                packId = DEMO_BASE_PACK_ID,
                bcp47 = "en",
                conceptId = "concept_bank_finance",
                domainTag = "finance",
                contextLabelAr = "المال والمؤسسات",
                targetDefinition = "A place where people keep or borrow money.",
                imageAssetId = "img_bank_finance",
                senseOrder = 1
            )
        )
        dao.insertSense(
            LexemeSenseEntity(
                senseId = "sense_bank_river",
                lexemeId = "lex_en_bank",
                packId = DEMO_BASE_PACK_ID,
                bcp47 = "en",
                conceptId = "concept_bank_river",
                domainTag = "nature",
                contextLabelAr = "الطبيعة والأنهار",
                targetDefinition = "The land alongside a river or stream.",
                imageAssetId = "img_bank_river",
                senseOrder = 2
            )
        )
        dao.insertSense(
            LexemeSenseEntity(
                senseId = "sense_water_drink",
                lexemeId = "lex_en_water",
                packId = DEMO_BASE_PACK_ID,
                bcp47 = "en",
                conceptId = "concept_water_drink",
                domainTag = "daily",
                contextLabelAr = "الحياة اليومية",
                targetDefinition = "A clear liquid that people drink.",
                imageAssetId = "img_water_glass",
                senseOrder = 1
            )
        )

        // Unit vocabulary refs (strictly referencing BASE pack + path + learning_bcp47 + sense_id)
        dao.insertUnitVocabRef(UnitVocabularyRefEntity(DEMO_UNIT_ID, DEMO_PATH_ID, DEMO_BASE_PACK_ID, "BASE", "en", "sense_water_drink", 1))
        dao.insertUnitVocabRef(UnitVocabularyRefEntity(DEMO_UNIT_ID, DEMO_PATH_ID, DEMO_BASE_PACK_ID, "BASE", "en", "sense_bank_finance", 2))
        dao.insertUnitVocabRef(UnitVocabularyRefEntity(DEMO_UNIT_ID, DEMO_PATH_ID, DEMO_BASE_PACK_ID, "BASE", "en", "sense_bank_river", 3))

        // Accepted translations per sense
        fun addTrans(id: String, senseId: String, text: String, primary: Boolean) =
            SenseTranslationEntity(
                translationId = id,
                senseId = senseId,
                packId = DEMO_GLOSSARY_PACK_ID,
                packType = "GLOSSARY",
                targetBcp47 = "en",
                supportBcp47 = "ar",
                translationText = text,
                normalizedText = TextNormalizer.normalize(text, "ar"),
                isPrimary = primary,
                isAcceptedAnswer = true
            )

        dao.insertTranslation(addTrans("tr_bank_fin_1", "sense_bank_finance", "مَصْرِف", true))
        dao.insertTranslation(addTrans("tr_bank_fin_2", "sense_bank_finance", "بنك", false))
        dao.insertTranslation(addTrans("tr_bank_riv_1", "sense_bank_river", "ضِفَّة نهر", true))
        dao.insertTranslation(addTrans("tr_bank_riv_2", "sense_bank_river", "ضفة", false))
        dao.insertTranslation(addTrans("tr_water_1", "sense_water_drink", "مَاء", true))
        dao.insertTranslation(addTrans("tr_water_2", "sense_water_drink", "مياه", false))

        // Examples scoped to exact sense_id
        dao.insertExample(
            ExampleSentenceEntity(
                exampleId = "ex_bank_fin",
                senseId = "sense_bank_finance",
                packId = DEMO_BASE_PACK_ID,
                bcp47 = "en",
                sentenceText = "I went to the bank to save money.",
                arabicPronunciation = null,
                supportTranslationAr = "ذهبتُ إلى المصرف لأحفظ المال."
            )
        )
        dao.insertExample(
            ExampleSentenceEntity(
                exampleId = "ex_bank_riv",
                senseId = "sense_bank_river",
                packId = DEMO_BASE_PACK_ID,
                bcp47 = "en",
                sentenceText = "We rested on the green bank of the river.",
                arabicPronunciation = null,
                supportTranslationAr = "استرحنا على ضفة النهر الخضراء."
            )
        )
        dao.insertExample(
            ExampleSentenceEntity(
                exampleId = "ex_water_1",
                senseId = "sense_water_drink",
                packId = DEMO_BASE_PACK_ID,
                bcp47 = "en",
                sentenceText = "Please drink a glass of fresh water.",
                arabicPronunciation = null,
                supportTranslationAr = "من فضلك اشرب كوباً من الماء العذب."
            )
        )
    }
}
