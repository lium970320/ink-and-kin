package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.MobileVersionDto
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class UpdateIntegrityTest {
    private val version = MobileVersionDto(sizeBytes = 123, sha256 = "a".repeat(64))
    @Test fun completeMatchingDownloadPasses() { UpdateIntegrity.verify(version, 123, "A".repeat(64)) }
    @Test fun truncatedDownloadIsRejected() {
        assertThrows(IOException::class.java) { UpdateIntegrity.verify(version, 122, "a".repeat(64)) }
    }
    @Test fun wrongHashIsRejected() {
        assertThrows(IOException::class.java) { UpdateIntegrity.verify(version, 123, "b".repeat(64)) }
    }
    @Test fun absentChecksumAndUnboundedSizesAreRejected() {
        listOf(version.copy(sha256 = ""), version.copy(sizeBytes = 0),
            version.copy(sizeBytes = UpdateIntegrity.MAX_APK_BYTES + 1)).forEach {
            assertThrows(IOException::class.java) { UpdateIntegrity.validateMetadata(it) }
        }
    }
    @Test fun unavailablePackageIsRejected() {
        assertThrows(IOException::class.java) { UpdateIntegrity.validateMetadata(version.copy(available = false)) }
    }
}
