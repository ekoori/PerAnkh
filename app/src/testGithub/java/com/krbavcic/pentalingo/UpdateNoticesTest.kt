package com.krbavcic.pentalingo

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class UpdateNoticesTest {

    /** A stand-in for Android's job scheduler, which holds the one daily look or nothing. */
    private class Scheduler(private val refuse: Boolean = false, private val fail: Exception? = null) : UpdateNotices.Jobs {
        var scheduled = false
        var asked = 0

        override fun scheduled() = scheduled

        override fun schedule(): Boolean {
            asked++
            fail?.let { throw it }
            scheduled = !refuse
            return !refuse
        }

        override fun cancel() {
            fail?.let { throw it }
            scheduled = false
        }
    }

    @Test
    fun `turning it on schedules the daily look once, and turning it off cancels it`() {
        val jobs = Scheduler()
        assertTrue(UpdateNotices.follow(true, jobs))
        // The app follows the setting at every start: a look already waiting is left as it is.
        assertTrue(UpdateNotices.follow(true, jobs))
        assertEquals(1, jobs.asked)
        assertTrue(jobs.scheduled)

        assertTrue(UpdateNotices.follow(false, jobs))
        assertFalse(jobs.scheduled)
    }

    @Test
    fun `a look Android will not schedule is a no, never a crash`() {
        // What Android 14 and later throw at an app that targets them, for a job that waits for a
        // network when the app may not see the network's state. 0.6.0 let it through, and stopped
        // at every start once the setting was on.
        val denied = SecurityException("android.permission.ACCESS_NETWORK_STATE required for jobs with a connectivity constraint")
        assertFalse(UpdateNotices.follow(true, Scheduler(fail = denied)))
        assertFalse(UpdateNotices.follow(true, Scheduler(fail = IllegalArgumentException("not a job Android will take"))))
        assertFalse(UpdateNotices.follow(true, Scheduler(refuse = true)))

        // Turning it off has nothing to put right, whatever Android says.
        assertTrue(UpdateNotices.follow(false, Scheduler(fail = denied)))
    }

    @Test
    fun `the GitHub build declares what the daily look needs`() {
        // Scheduling the look throws without the first two: waiting for a network needs
        // ACCESS_NETWORK_STATE on Android 14 and later (0.6.0 lacked it), staying scheduled after a
        // restart RECEIVE_BOOT_COMPLETED. POST_NOTIFICATIONS is asked for when the setting is
        // turned on, and only the system may start the job.
        val manifests = listOf("src/main/AndroidManifest.xml", "src/github/AndroidManifest.xml").map { read(File(it)) }
        val declared = manifests.flatMap { it.all("uses-permission") }.map { it.android("name") }
        for (needed in listOf("ACCESS_NETWORK_STATE", "RECEIVE_BOOT_COMPLETED", "POST_NOTIFICATIONS")) {
            assertTrue("android.permission.$needed is not declared", "android.permission.$needed" in declared)
        }
        val job = manifests.flatMap { it.all("service") }.single { it.android("name") == ".UpdateCheckJob" }
        assertEquals("android.permission.BIND_JOB_SERVICE", job.android("permission"))
    }

    private fun read(manifest: File): Element =
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(manifest).documentElement

    private fun Element.all(tag: String): List<Element> =
        getElementsByTagName(tag).let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }

    private fun Element.android(attribute: String): String =
        getAttributeNS("http://schemas.android.com/apk/res/android", attribute)
}
