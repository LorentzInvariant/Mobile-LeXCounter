package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DocumentFileType(val label: String) {
    PDF("PDF"),
    JPEG("JPEG"),
    PNG("PNG"),
    TEXT("TEXT")
}

enum class DocumentStatus(val wireName: String) {
    READY("ready"),
    PROCESSING("processing"),
    ANALYSED("analysed"),
    ERROR("error")
}

@Serializable
data class ArchivalDocument(
    val id: String,
    val filename: String,
    val fileType: DocumentFileType,
    val mimeType: String,
    val fileSizeBytes: Long,
    val status: DocumentStatus,
    val errorMessage: String? = null,
    val localFilePath: String? = null,
    val isHandwritten: Boolean = false,
    val pageCount: Int = 1,
    val pages: List<String> = emptyList(),
    val extractedText: String = "",
    val uncertainSegments: List<String> = emptyList(),
    val sourceDescription: String = "Uploaded Document",
    val createdAt: String = "",
    val sortTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "archival_documents")
data class ArchivalDocumentEntity(
    @PrimaryKey val id: String,
    val filename: String,
    val fileType: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val status: String,
    val errorMessage: String?,
    val localFilePath: String?,
    val isHandwritten: Boolean,
    val pageCount: Int,
    val pagesJson: String,
    val extractedText: String,
    val uncertainSegmentsJson: String,
    val sourceDescription: String,
    val createdAt: String,
    val sortTimestamp: Long
)

private val jsonCodec = Json { ignoreUnknownKeys = true }

fun ArchivalDocument.toEntity(): ArchivalDocumentEntity {
    return ArchivalDocumentEntity(
        id = id,
        filename = filename,
        fileType = fileType.name,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        status = status.name,
        errorMessage = errorMessage,
        localFilePath = localFilePath,
        isHandwritten = isHandwritten,
        pageCount = pageCount,
        pagesJson = jsonCodec.encodeToString(pages),
        extractedText = extractedText,
        uncertainSegmentsJson = jsonCodec.encodeToString(uncertainSegments),
        sourceDescription = sourceDescription,
        createdAt = createdAt,
        sortTimestamp = sortTimestamp
    )
}

fun ArchivalDocumentEntity.toDomain(): ArchivalDocument {
    val parsedPages = try {
        jsonCodec.decodeFromString<List<String>>(pagesJson)
    } catch (_: Exception) {
        emptyList()
    }
    val parsedUncertain = try {
        jsonCodec.decodeFromString<List<String>>(uncertainSegmentsJson)
    } catch (_: Exception) {
        emptyList()
    }
    val parsedType = try {
        DocumentFileType.valueOf(fileType)
    } catch (_: Exception) {
        DocumentFileType.PDF
    }
    val parsedStatus = try {
        DocumentStatus.valueOf(status)
    } catch (_: Exception) {
        DocumentStatus.ANALYSED
    }

    return ArchivalDocument(
        id = id,
        filename = filename,
        fileType = parsedType,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        status = parsedStatus,
        errorMessage = errorMessage,
        localFilePath = localFilePath,
        isHandwritten = isHandwritten,
        pageCount = pageCount,
        pages = parsedPages,
        extractedText = extractedText,
        uncertainSegments = parsedUncertain,
        sourceDescription = sourceDescription,
        createdAt = createdAt,
        sortTimestamp = sortTimestamp
    )
}

object SampleSpecimens {
    private val newtonPage1 = """My Design in this Book is not to explain the Properties of Light by Hypotheses, but to propose and prove them by Reason and Experiments: In order to which I shall premise the following Definitions and Axioms.

By the Rays of Light I understand its least Parts, and those as well Successive in the same Lines, as Contemporary in several Lines. For it is manifest that Light consists of Parts, both Successive and Contemporary; because in the same place you may stop that which comes one moment, and let pass that which comes presently after; and at the same time you may stop it in any one place, and let it pass in any other. That part of Light which is stopp'd cannot be the same with that which is let pass. The least Light or part of Light, which may be stopp'd alone without the rest of the Light, or propagated alone, or do or suffer any thing alone, which the rest of the Light doth not or suffers not, I call a Ray of Light.

Refrangibility of the Rays of Light, is their Disposition to be refracted or turned out of their Way in passing out of one transparent Body or Medium into another. And a greater or less [refrangibility?] of Rays, is their Disposition to be turned more or less out of their Way in like Incidences on the same Medium."""

    private val newtonPage2 = """Reflexibility of Rays, is their Disposition to be reflected or turned back into the same Medium from any other Medium upon whose Surface they fall. And Rays are more or less reflexible, which are turned back more or less easily.

The Light of the Sun consists of Rays differently Refrangible. The Rays which differ in Refrangibility, when parted from one another, appear coloured with different Colours. In a dark Chamber, at a round Hole about one third Part of an Inch broad made in the Shut of a Window, I placed a Glass Prism, whereby the Beam of the Sun's Light, which came in at that Hole, might be refracted upwards toward the opposite Wall of the Chamber, and there form a coloured Image of the Sun. The Axis of the Prism was perpendicular to the incident Rays. About this Axis I turned the Prism slowly, and saw the refracted Light on the Wall, or coloured Image of the Sun, first to descend, and then to ascend. Between the Descent and Ascent, when the Image seemed Stationary, I stopped the Prism, and fixed it in that Posture, that it should be moved no more."""

    private val faradayPage1 = """Have had an iron ring made (soft iron), iron round and seven-eighths of an inch thick and ring six inches in external diameter. Wound many coils of copper wire round one half, the coils being separated by twine and calico — there were three lengths of wire each about twenty-four feet long and they could be connected as one length or used as separate lengths. By trial with a trough each was insulated from the other. Will call this side of the ring A. On the other side but separated by an interval was wound wire in two pieces together amounting to about sixty feet in length, the direction being as with the former coils; this side call B.

Charged a battery of ten pairs of plates four inches square. Made the coil on B side one coil and connected its extremities by a copper wire passing to a distance and just over a magnetic needle (three feet from iron ring). Then connected the ends of one of the pieces on A side with battery; immediately a sensible effect on needle. It oscillated and settled at last in original position. On breaking connection of A side with battery again a disturbance of the needle.

Connected the ends of the compound coil B with the [galvanometer?] by long copper wire. When contact was made on side A, the needle deflected strongly; while contact continued, the needle returned to rest; when contact was broken, the needle deflected in the opposite direction [illegible] showing a transient current induced by the magnetic state of the iron ring."""

    val ARCHIVAL_SPECIMENS: List<ArchivalDocument> = listOf(
        ArchivalDocument(
            id = "specimen-newton-optics",
            filename = "Newton_Opticks_Book_I_1704.pdf",
            fileType = DocumentFileType.PDF,
            mimeType = "application/pdf",
            fileSizeBytes = 1_845_200L,
            status = DocumentStatus.ANALYSED,
            isHandwritten = false,
            pageCount = 2,
            sourceDescription = "Sample Printed Document (1704)",
            createdAt = "1704-04-01",
            uncertainSegments = listOf("[refrangibility?]"),
            pages = listOf(newtonPage1, newtonPage2),
            extractedText = "--- Page 1 ---\n$newtonPage1\n\n--- Page 2 ---\n$newtonPage2",
            sortTimestamp = 1_700_000_002_000L
        ),
        ArchivalDocument(
            id = "specimen-faraday-diary",
            filename = "Faraday_Laboratory_Folio_1831.jpg",
            fileType = DocumentFileType.JPEG,
            mimeType = "image/jpeg",
            fileSizeBytes = 942_100L,
            status = DocumentStatus.ANALYSED,
            isHandwritten = true,
            pageCount = 1,
            sourceDescription = "Cursive Laboratory Manuscript · Royal Institution (1831)",
            createdAt = "1831-08-29",
            uncertainSegments = listOf("[galvanometer?]", "[illegible]"),
            pages = listOf(faradayPage1),
            extractedText = "--- Page 1 ---\n$faradayPage1",
            sortTimestamp = 1_700_000_001_000L
        )
    )
}
