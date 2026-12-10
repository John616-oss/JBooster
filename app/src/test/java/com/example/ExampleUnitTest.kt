package com.example

import com.example.model.DeviceSnapshot
import com.example.model.GpuInfo
import com.example.model.GraphicsApiMode
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatRelativeTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun `device snapshot computes performance index and supported fps`() {
    val optimal = DeviceSnapshot(
      ramTotalBytes = 8_000_000_000L,
      ramAvailableBytes = 5_800_000_000L,
      storageTotalBytes = 128_000_000_000L,
      storageAvailableBytes = 95_000_000_000L,
      batteryPercent = 90,
      batteryTempCelsius = 32f,
      maxSupportedRefreshRateHz = 120f,
    )
    assertTrue(optimal.performanceIndex in 75..100)
    assertTrue(optimal.isFpsSupported(60))
    assertTrue(optimal.isFpsSupported(120))
    assertFalse(optimal.isFpsSupported(144))

    val thermalStressed = DeviceSnapshot(
      ramTotalBytes = 4_000_000_000L,
      ramAvailableBytes = 350_000_000L,
      storageTotalBytes = 64_000_000_000L,
      storageAvailableBytes = 3_000_000_000L,
      batteryPercent = 15,
      batteryTempCelsius = 44f,
      maxSupportedRefreshRateHz = 60f,
    )
    assertTrue(thermalStressed.performanceIndex < 30)
    assertFalse(thermalStressed.isFpsSupported(90))
  }

  @Test
  fun `graphics api support allows vulkan only when hardware supports vulkan`() {
    val vulkanCapable = DeviceSnapshot(
      gpuInfo = GpuInfo(vulkanSupported = true, vulkanVersion = "Vulkan 1.3")
    )
    assertTrue(vulkanCapable.isGraphicsApiSupported(GraphicsApiMode.AUTO))
    assertTrue(vulkanCapable.isGraphicsApiSupported(GraphicsApiMode.OPENGL_ES))
    assertTrue(vulkanCapable.isGraphicsApiSupported(GraphicsApiMode.VULKAN))

    val openGlOnly = DeviceSnapshot(
      gpuInfo = GpuInfo(vulkanSupported = false, vulkanVersion = "Not Supported")
    )
    assertTrue(openGlOnly.isGraphicsApiSupported(GraphicsApiMode.AUTO))
    assertTrue(openGlOnly.isGraphicsApiSupported(GraphicsApiMode.OPENGL_ES))
    assertFalse(openGlOnly.isGraphicsApiSupported(GraphicsApiMode.VULKAN))
  }

  @Test
  fun `formatBytes and formatDurationSeconds format values accurately`() {
    assertEquals("0 B", formatBytes(0L))
    assertEquals("512 B", formatBytes(512L))
    assertEquals("2 KB", formatBytes(2048L))
    assertEquals("00:05", formatDurationSeconds(5L))
    assertEquals("02:05", formatDurationSeconds(125L))
    assertEquals("01:01:01", formatDurationSeconds(3661L))
  }

  @Test
  fun `formatRelativeTime handles zero and recent timestamps`() {
    assertEquals("Never", formatRelativeTime(0L))
    assertEquals("Just now", formatRelativeTime(System.currentTimeMillis() - 5_000L))
  }
}
