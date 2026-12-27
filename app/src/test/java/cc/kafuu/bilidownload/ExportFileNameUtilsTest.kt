package cc.kafuu.bilidownload

import cc.kafuu.bilidownload.common.constant.DownloadResourceType
import cc.kafuu.bilidownload.common.utils.DownloadFileNameUtils
import cc.kafuu.bilidownload.common.utils.ExportFileNameUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportFileNameUtilsTest {
    private val context = DownloadFileNameUtils.TemplateContext(
        videoName = "视频标题",
        partName = "第二集",
    )

    @Test
    fun buildFileName_defaultsToOriginalExportFormatForAllResourceTypes() {
        listOf(
            DownloadResourceType.AUDIO,
            DownloadResourceType.VIDEO,
            DownloadResourceType.MIXED,
        ).forEach { type ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = type,
                context = context,
                extension = "mp4",
                templates = ExportFileNameUtils.Templates(),
            )

            assertEquals("视频标题 - 第二集.mp4", fileName)
        }
    }

    @Test
    fun buildFileName_usesTheTemplateForTheActualResourceType() {
        val templates = ExportFileNameUtils.Templates(
            audio = "音频-{PartName}",
            video = "视频-{VideoName}",
            mixed = "{PartName}_{VideoName}",
        )
        val expectedNames = mapOf(
            DownloadResourceType.AUDIO to "音频-第二集",
            DownloadResourceType.VIDEO to "视频-视频标题",
            DownloadResourceType.MIXED to "第二集_视频标题",
        )
        expectedNames.forEach { (type, expectedName) ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = type,
                context = context,
                extension = "mkv",
                templates = templates,
            )

            assertEquals("$expectedName.mkv", fileName)
        }
    }

    @Test
    fun buildFileName_fallsBackToTitleWhenTemplateIsEmptyOrInvalid() {
        listOf("", "   ", " /:*? ").forEach { template ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = DownloadResourceType.AUDIO,
                context = context,
                extension = "m4a",
                templates = ExportFileNameUtils.Templates(audio = template),
            )

            assertEquals("视频标题 - 第二集.m4a", fileName)
        }
    }

    @Test
    fun buildFileName_sanitizesTemplateAndTitles() {
        val fileName = ExportFileNameUtils.buildFileName(
            resourceType = DownloadResourceType.VIDEO,
            context = DownloadFileNameUtils.TemplateContext(
                videoName = "Video/Name",
                partName = "Part:2"
            ),
            extension = "mp4",
            templates = ExportFileNameUtils.Templates(video = "目录/{PartName}?{VideoName}"),
        )

        assertEquals("目录_Part_2_Video_Name.mp4", fileName)
    }

    @Test
    fun buildFileName_keepsTheActualExtensionIncludingConvertedAndExtensionlessFiles() {
        listOf("aac", "m4a", "mp4", "mkv", "").forEach { extension ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = DownloadResourceType.AUDIO,
                context = context,
                extension = extension,
                templates = ExportFileNameUtils.Templates(audio = "{PartName}"),
            )
            val suffix = if (extension.isEmpty()) "" else ".$extension"

            assertEquals("第二集$suffix", fileName)
        }
    }

    @Test
    fun buildFileName_truncatesChineseAndEmojiWithoutSplittingCodePoints() {
        val fileName = ExportFileNameUtils.buildFileName(
            resourceType = DownloadResourceType.MIXED,
            context = DownloadFileNameUtils.TemplateContext(
                videoName = "测🎵".repeat(100),
                partName = "P1"
            ),
            extension = "mp4",
            templates = ExportFileNameUtils.Templates(mixed = "{VideoName}"),
        )

        assertEquals("测🎵".repeat(33) + "测.mp4", fileName)
        assertTrue(fileName.toByteArray(Charsets.UTF_8).size <= 240)
    }

    /** 单项与批量导出共用此入口，标题中的每个受限字符都必须被替换。 */
    @Test
    fun buildFileName_replacesEveryCharacterReportedInIssue73() {
        listOf('\\', '/', ':', '*', '?', '"', '<', '>', '|').forEach { illegal ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = DownloadResourceType.MIXED,
                context = DownloadFileNameUtils.TemplateContext(
                    videoName = "标题${illegal}后",
                    partName = "P${illegal}1",
                ),
                extension = "mp4",
                templates = ExportFileNameUtils.Templates(mixed = "{VideoName} - {PartName}"),
            )

            assertFalse("$illegal should not remain in $fileName", fileName.contains(illegal))
            assertEquals("标题_后 - P_1.mp4", fileName)
        }
    }

    @Test
    fun buildFileName_replacesAllIllegalCharactersTogether() {
        val fileName = ExportFileNameUtils.buildFileName(
            resourceType = DownloadResourceType.MIXED,
            context = DownloadFileNameUtils.TemplateContext(
                videoName = """a\/:*?"<>|b""",
                partName = "P1",
            ),
            extension = "mp4",
            templates = ExportFileNameUtils.Templates(mixed = "{VideoName} - {PartName}"),
        )

        assertEquals("a_b - P1.mp4", fileName)
    }

    /** 单 P 视频的分 P 名与稿件标题相同时，默认模板不应把标题拼两遍。 */
    @Test
    fun buildFileName_deduplicatesPartNameWhenEqualToVideoName() {
        val title = "在百万豪装录音棚大声听 王菲《人间》【Hi-res】"
        val singlePartContext = DownloadFileNameUtils.TemplateContext(
            videoName = title,
            partName = title,
        )
        listOf(
            DownloadResourceType.AUDIO,
            DownloadResourceType.VIDEO,
            DownloadResourceType.MIXED,
        ).forEach { type ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = type,
                context = singlePartContext,
                extension = "mp4",
                templates = ExportFileNameUtils.Templates(),
            )

            assertEquals("$title.mp4", fileName)
            assertEquals(1, fileName.split(title).size - 1)
        }
    }

    /** 大小写或首尾空白不同的重复标题同样应自动去重。 */
    @Test
    fun buildFileName_deduplicatesPartNameIgnoringCaseAndTrimming() {
        val fileName = ExportFileNameUtils.buildFileName(
            resourceType = DownloadResourceType.MIXED,
            context = DownloadFileNameUtils.TemplateContext(
                videoName = "  Title  ",
                partName = "title",
            ),
            extension = "mp4",
            templates = ExportFileNameUtils.Templates(),
        )

        assertEquals("Title.mp4", fileName)
    }

    /** 自定义模板中省略重复分 P 后，不能留下多余分隔符。 */
    @Test
    fun buildFileName_deduplicatesPartNameInCustomTemplatesWithoutExtraSeparators() {
        val context = DownloadFileNameUtils.TemplateContext(
            videoName = "标题",
            partName = "标题",
        )
        val cases = listOf(
            "{VideoName} - {PartName} - 1080P" to "标题 - 1080P.mp4",
            "{VideoName}_{PartName}_1080P" to "标题_1080P.mp4",
            "{VideoName}-{PartName}" to "标题.mp4",
            "{PartName} - {VideoName}" to "标题.mp4",
        )
        cases.forEach { (template, expected) ->
            val fileName = ExportFileNameUtils.buildFileName(
                resourceType = DownloadResourceType.MIXED,
                context = context,
                extension = "mp4",
                templates = ExportFileNameUtils.Templates(mixed = template),
            )

            assertEquals(template, expected, fileName)
        }
    }

    /** 只使用 {PartName} 的模板不能因去重而被清空。 */
    @Test
    fun buildFileName_keepsPartOnlyTemplateWhenNamesAreEqual() {
        val fileName = ExportFileNameUtils.buildFileName(
            resourceType = DownloadResourceType.VIDEO,
            context = DownloadFileNameUtils.TemplateContext(
                videoName = "标题",
                partName = "标题",
            ),
            extension = "mp4",
            templates = ExportFileNameUtils.Templates(video = "{PartName}"),
        )

        assertEquals("标题.mp4", fileName)
    }

    /** 去重应先于 UTF-8 字节截断执行，避免重复标题挤占有效字符。 */
    @Test
    fun buildFileName_deduplicatesBeforeTruncatingOverlongSinglePartTitle() {
        val title = "测🎵".repeat(100)
        val fileName = ExportFileNameUtils.buildFileName(
            resourceType = DownloadResourceType.MIXED,
            context = DownloadFileNameUtils.TemplateContext(
                videoName = title,
                partName = title,
            ),
            extension = "mp4",
            templates = ExportFileNameUtils.Templates(),
        )

        assertEquals("测🎵".repeat(33) + "测.mp4", fileName)
        assertTrue(fileName.toByteArray(Charsets.UTF_8).size <= 240)
    }
}
