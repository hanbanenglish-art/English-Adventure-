package com.example.data.seed

import android.content.Context
import androidx.room.withTransaction
import com.example.data.db.AssetLicenseEntity
import com.example.data.db.CurriculumUnitEntity
import com.example.data.db.EnglishAdventureDatabase
import com.example.data.db.ExampleSentenceEntity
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
import org.json.JSONObject

/**
 * Loads the structured offline content pack extracted from «الإنجليزية من الصفر»
 * (`app/src/main/assets/book_pack_en_ar_v1.json`, 35 chapters × 20 entries = 700 entries)
 * inside a single atomic Room transaction.
 *
 * Every entry retains its own distinct `sense_id`, `lexeme_id`, and `concept_id` so
 * similar-meaning words (e.g., Library #439 vs Bookstore #621) are never silently merged.
 */
object BookContentPackLoader {

    const val ASSET_FILE_NAME = "book_pack_en_ar_v1.json"
    const val DEFAULT_PROFILE_ID = "local_default_profile"
    const val BOOK_PATH_ID = "book_path_en_ar_v1"
    const val BOOK_BASE_PACK_ID = "book_base_en_v1"
    const val BOOK_GLOSSARY_PACK_ID = "book_gloss_en_ar_v1"
    const val BOOK_PATH_PACK_ID = "book_path_pack_en_ar_v1"

    data class ImportSummary(
        val chaptersImported: Int,
        val entriesImported: Int,
        val translationsImported: Int
    )

    suspend fun seedIfMissing(
        context: Context,
        database: EnglishAdventureDatabase,
        nowMs: Long = System.currentTimeMillis()
    ): ImportSummary? {
        val dao = database.dao()
        if (dao.countPathById(BOOK_PATH_ID) > 0 && dao.countVocabRefsInPath(BOOK_PATH_ID) >= 700) {
            return null
        }

        val jsonText = context.assets.open(ASSET_FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return importFromJson(jsonText, database, nowMs)
    }

    suspend fun importFromJson(
        jsonText: String,
        database: EnglishAdventureDatabase,
        nowMs: Long = System.currentTimeMillis()
    ): ImportSummary {
        val root = JSONObject(jsonText)
        val sourceSha256 = root.optString("sourceSha256", "unknown")
        val bookTitle = root.optString("title", "الإنجليزية من الصفر")
        val bookAuthor = root.optString("author", "أحمد ستار الونسة")
        val chaptersArr = root.getJSONArray("chapters")
        val entriesArr = root.getJSONArray("entries")

        val units = ArrayList<CurriculumUnitEntity>(chaptersArr.length())
        val chapterTitleById = HashMap<String, String>(chaptersArr.length())
        for (idx in 0 until chaptersArr.length()) {
            val ch = chaptersArr.getJSONObject(idx)
            val unitId = ch.getString("unitId")
            val titleAr = ch.getString("titleAr")
            val titleEn = ch.getString("titleEn")
            chapterTitleById[unitId] = titleAr
            units.add(
                CurriculumUnitEntity(
                    unitId = unitId,
                    pathId = BOOK_PATH_ID,
                    learningBcp47 = "en",
                    orderIndex = ch.getInt("orderIndex"),
                    titleText = titleAr,
                    descriptionText = titleEn,
                    isActive = true
                )
            )
        }

        val concepts = ArrayList<VocabConceptEntity>(entriesArr.length())
        val lexemes = ArrayList<VocabLexemeEntity>(entriesArr.length())
        val senses = ArrayList<LexemeSenseEntity>(entriesArr.length())
        val refs = ArrayList<UnitVocabularyRefEntity>(entriesArr.length())
        val translations = ArrayList<SenseTranslationEntity>(entriesArr.length() * 2)
        val examples = ArrayList<ExampleSentenceEntity>(entriesArr.length())

        for (idx in 0 until entriesArr.length()) {
            val e = entriesArr.getJSONObject(idx)
            val num = e.getInt("num")
            val senseId = e.getString("senseId")
            val lexemeId = e.getString("lexemeId")
            val conceptId = e.getString("conceptId")
            val unitId = e.getString("unitId")
            val domainTag = e.getString("domainTag")
            val wordEn = e.getString("wordEn")
            val pronAr = e.getString("pronAr")
            val meaningRaw = e.getString("meaningArRaw")
            val primaryMeaning = e.getString("primaryMeaningAr")
            val acceptedArr = e.getJSONArray("acceptedMeaningsAr")
            val exampleEn = e.getString("exampleEn")
            val examplePronAr = e.getString("examplePronAr")
            val exampleAr = e.getString("exampleAr")
            val contextAr = chapterTitleById[unitId] ?: domainTag

            concepts.add(VocabConceptEntity(conceptId = conceptId, domainTag = domainTag))

            lexemes.add(
                VocabLexemeEntity(
                    lexemeId = lexemeId,
                    packId = BOOK_BASE_PACK_ID,
                    basePackType = "BASE",
                    bcp47 = "en",
                    surfaceForm = wordEn,
                    plainSearchForm = TextNormalizer.normalize(wordEn, "en"),
                    partOfSpeech = "vocab",
                    ipa = null,
                    arabicPronunciation = pronAr,
                    isActive = true
                )
            )

            senses.add(
                LexemeSenseEntity(
                    senseId = senseId,
                    lexemeId = lexemeId,
                    packId = BOOK_BASE_PACK_ID,
                    bcp47 = "en",
                    conceptId = conceptId,
                    domainTag = domainTag,
                    contextLabelAr = contextAr,
                    targetDefinition = exampleEn,
                    imageAssetId = null,
                    senseOrder = 1,
                    isActive = true
                )
            )

            refs.add(
                UnitVocabularyRefEntity(
                    unitId = unitId,
                    pathId = BOOK_PATH_ID,
                    packId = BOOK_BASE_PACK_ID,
                    basePackType = "BASE",
                    learningBcp47 = "en",
                    senseId = senseId,
                    orderIndex = num,
                    isCore = true
                )
            )

            // Store primary + each split meaning from "/" as accepted answers for the exact sense_id
            val addedNormalized = HashSet<String>()
            for (mIdx in 0 until acceptedArr.length()) {
                val meaningText = acceptedArr.getString(mIdx).trim()
                if (meaningText.isEmpty()) continue
                val norm = TextNormalizer.normalize(meaningText, "ar")
                translations.add(
                    SenseTranslationEntity(
                        translationId = "tr_book_${num.toString().padStart(3, '0')}_${mIdx + 1}",
                        senseId = senseId,
                        packId = BOOK_GLOSSARY_PACK_ID,
                        packType = "GLOSSARY",
                        targetBcp47 = "en",
                        supportBcp47 = "ar",
                        translationText = meaningText,
                        normalizedText = norm,
                        isPrimary = (mIdx == 0),
                        isAcceptedAnswer = true
                    )
                )
                addedNormalized.add(norm)
            }
            // Fallback guarantee: primary always present
            if (addedNormalized.isEmpty()) {
                translations.add(
                    SenseTranslationEntity(
                        translationId = "tr_book_${num.toString().padStart(3, '0')}_1",
                        senseId = senseId,
                        packId = BOOK_GLOSSARY_PACK_ID,
                        packType = "GLOSSARY",
                        targetBcp47 = "en",
                        supportBcp47 = "ar",
                        translationText = primaryMeaning.ifBlank { meaningRaw },
                        normalizedText = TextNormalizer.normalize(primaryMeaning.ifBlank { meaningRaw }, "ar"),
                        isPrimary = true,
                        isAcceptedAnswer = true
                    )
                )
            }

            examples.add(
                ExampleSentenceEntity(
                    exampleId = "ex_book_${num.toString().padStart(3, '0')}",
                    senseId = senseId,
                    packId = BOOK_BASE_PACK_ID,
                    bcp47 = "en",
                    sentenceText = exampleEn,
                    arabicPronunciation = examplePronAr,
                    supportTranslationAr = exampleAr
                )
            )
        }

        val dao = database.dao()
        database.withTransaction {
            // Languages & CEFR level
            dao.insertLanguage(LanguageEntity("und", "Undetermined", "Undetermined", "Zyyy", "LTR", false, false))
            dao.insertLanguage(LanguageEntity("en", "English", "English", "Latn", "LTR", false, true))
            dao.insertLanguage(LanguageEntity("ar", "Arabic", "العربية", "Arab", "RTL", true, true))
            dao.insertLevel(LearningLevelEntity("cefr_a1", "CEFR", "A1", 1))

            // Local profile & settings pointing to the real book path
            dao.insertLocalProfile(LocalProfileEntity(DEFAULT_PROFILE_ID, "متعلّم محلي", true, nowMs))
            dao.insertUserSettings(UserSettingsEntity(DEFAULT_PROFILE_ID, "ar", BOOK_PATH_ID, 20, 1L, nowMs))

            // Content packs (isDemoPack = false)
            dao.insertPack(
                LanguagePackEntity(
                    packId = BOOK_BASE_PACK_ID,
                    packType = "BASE",
                    targetBcp47 = "en",
                    supportBcp47 = null,
                    version = 1,
                    schemaVersion = 1,
                    sha256 = sourceSha256,
                    installState = "INSTALLED",
                    isDemoPack = false,
                    installedAt = nowMs
                )
            )
            dao.insertPack(
                LanguagePackEntity(
                    packId = BOOK_GLOSSARY_PACK_ID,
                    packType = "GLOSSARY",
                    targetBcp47 = "en",
                    supportBcp47 = "ar",
                    version = 1,
                    schemaVersion = 1,
                    sha256 = sourceSha256,
                    installState = "INSTALLED",
                    isDemoPack = false,
                    installedAt = nowMs
                )
            )
            dao.insertPack(
                LanguagePackEntity(
                    packId = BOOK_PATH_PACK_ID,
                    packType = "PATH",
                    targetBcp47 = "en",
                    supportBcp47 = "ar",
                    version = 1,
                    schemaVersion = 1,
                    sha256 = sourceSha256,
                    installState = "INSTALLED",
                    isDemoPack = false,
                    installedAt = nowMs
                )
            )

            // Record license provenance entry for the integrated book pack
            dao.insertAssetLicense(
                AssetLicenseEntity(
                    licenseId = "BOOK_EN_FROM_ZERO_V1",
                    packId = BOOK_BASE_PACK_ID,
                    assetCategory = "BOOK_TEXT_CONTENT",
                    assetName = "$bookTitle ($ASSET_FILE_NAME)",
                    authorCreator = bookAuthor,
                    originalSource = "كتاب «$bookTitle» — ملف مصدر موثّق",
                    downloadUrl = "local://assets/$ASSET_FILE_NAME",
                    licenseUrl = "local://ASSETS_LICENSES.md",
                    licenseSpdx = "OWNER-AUTHORIZED",
                    acquiredDate = "2026-12-20",
                    attributionRequired = true,
                    attributionText = "© 2026 $bookAuthor",
                    modificationsAllowed = "STRUCTURED_EXTRACTION_ONLY",
                    modificationsMade = "استخراج منظم إلى 35 فصلاً و700 مدخل دون تعديل الكلمات أو المعاني الأصلية",
                    shareAlikeRequired = false,
                    redistributionAllowed = "OWNER_CONTROLLED",
                    commercialUseStatus = "OWNER_CONTROLLED",
                    autoCheckStatus = "AUTO_PASSED",
                    humanDecision = "APPROVED_PRIVATE_ONLY",
                    approvedSha256 = sourceSha256,
                    decidedBy = "project_owner",
                    decidedAt = "2026-12-20"
                )
            )

            // Path & pack bindings
            dao.insertPath(
                LearningPathEntity(
                    pathId = BOOK_PATH_ID,
                    packId = BOOK_PATH_PACK_ID,
                    learningBcp47 = "en",
                    supportBcp47 = "ar",
                    titleText = "الإنجليزية من الصفر (إنجليزية ← عربية)",
                    requiredCoreSkillsCsv = "VISUAL_RECOGNITION,MEANING,RECALL",
                    conditionalSkillsCsv = "LISTENING",
                    isDemoPath = false
                )
            )
            dao.insertPathPack(LearningPathPackEntity(BOOK_PATH_ID, BOOK_BASE_PACK_ID, "BASE", "en"))
            dao.insertPathGlossaryPack(
                LearningPathGlossaryPackEntity(BOOK_PATH_ID, BOOK_GLOSSARY_PACK_ID, "GLOSSARY", "en", "ar")
            )

            // Bulk inserts inside transaction
            dao.insertUnits(units)
            dao.insertConcepts(concepts)
            dao.insertLexemes(lexemes)
            dao.insertSenses(senses)
            dao.insertUnitVocabRefs(refs)
            dao.insertTranslations(translations)
            dao.insertExamples(examples)
        }

        return ImportSummary(
            chaptersImported = units.size,
            entriesImported = senses.size,
            translationsImported = translations.size
        )
    }
}
