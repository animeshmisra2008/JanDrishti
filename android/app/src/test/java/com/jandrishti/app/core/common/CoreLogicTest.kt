package com.jandrishti.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneUtilsTest {
    @Test
    fun `normalises common Indian formats to ten digits`() {
        assertEquals("9876543210", PhoneUtils.normalize("+91 98765 43210"))
        assertEquals("9876543210", PhoneUtils.normalize("098765-43210"))
        assertEquals("9876543210", PhoneUtils.normalize("91 9876543210"))
        assertEquals("9876543210", PhoneUtils.normalize("9876543210"))
    }

    @Test
    fun `validates only mobile numbers starting with six to nine`() {
        assertTrue(PhoneUtils.isValid("9876543210"))
        assertTrue(PhoneUtils.isValid("+91 61234 56789"))
        assertFalse(PhoneUtils.isValid("5123456789"))
        assertFalse(PhoneUtils.isValid("98765"))
        assertNotNull(PhoneUtils.errorFor("12345"))
        assertNull(PhoneUtils.errorFor("9000000001"))
    }

    @Test
    fun `formats e164 and display values`() {
        assertEquals("+919876543210", PhoneUtils.toE164("9876543210"))
        assertEquals("+91 98765 43210", PhoneUtils.formatDisplay("9876543210"))
        assertEquals("98765", PhoneUtils.sanitizeTyping("98765abc43210").take(5))
    }
}

class IdempotencyTest {
    @Test
    fun `generated keys are valid and unique`() {
        val first = Idempotency.newKey()
        val second = Idempotency.newKey()
        assertTrue(Idempotency.isValid(first))
        assertTrue(Idempotency.isValid(second))
        assertTrue(first != second)
        assertEquals(36, first.length)
    }

    @Test
    fun `rejects blank short and non printable keys`() {
        assertFalse(Idempotency.isValid(null))
        assertFalse(Idempotency.isValid(""))
        assertFalse(Idempotency.isValid("short"))
        assertFalse(Idempotency.isValid("has space in it"))
        assertFalse(Idempotency.isValid("x".repeat(65)))
    }
}

class OutboxStateTest {
    @Test
    fun `happy path is draft queued uploading submitted`() {
        assertTrue(OutboxState.DRAFT.canTransitionTo(OutboxState.QUEUED))
        assertTrue(OutboxState.QUEUED.canTransitionTo(OutboxState.UPLOADING))
        assertTrue(OutboxState.UPLOADING.canTransitionTo(OutboxState.SUBMITTED))
        assertFalse(OutboxState.SUBMITTED.canTransitionTo(OutboxState.QUEUED))
        assertFalse(OutboxState.DRAFT.canTransitionTo(OutboxState.SUBMITTED))
    }

    @Test
    fun `failed items only move back to queued`() {
        assertTrue(OutboxState.FAILED.canTransitionTo(OutboxState.QUEUED))
        assertFalse(OutboxState.FAILED.canTransitionTo(OutboxState.SUBMITTED))
        assertTrue(OutboxState.UPLOADING.canTransitionTo(OutboxState.FAILED))
    }

    @Test
    fun `parses unknown values as draft`() {
        assertEquals(OutboxState.QUEUED, OutboxState.parse("QUEUED"))
        assertEquals(OutboxState.DRAFT, OutboxState.parse("nonsense"))
        assertEquals(OutboxState.DRAFT, OutboxState.parse(null))
    }
}

class DraftValidatorTest {
    private fun validInput() = DraftInput(
        category = "overflowing_bin",
        title = "Overflowing bin near the metro",
        description = "Waste has spilled onto the footpath and is blocking pedestrians.",
        addressText = "12th Main, Indiranagar",
        latitude = 12.9784,
        longitude = 77.6408,
        photoCount = 1,
    )

    @Test
    fun `valid draft has no errors`() {
        assertTrue(DraftValidator.validate(validInput()).isEmpty())
    }

    @Test
    fun `flags missing category, short text, missing location and no photo`() {
        val errors = DraftValidator.validate(
            validInput().copy(
                category = null,
                title = "Bin",
                description = "short",
                addressText = " ",
                latitude = null,
                longitude = null,
                photoCount = 0,
            ),
        )
        assertTrue(DraftField.CATEGORY in errors)
        assertTrue(DraftField.TITLE in errors)
        assertTrue(DraftField.DESCRIPTION in errors)
        assertTrue(DraftField.ADDRESS in errors)
        assertTrue(DraftField.LOCATION in errors)
        assertTrue(DraftField.PHOTOS in errors)
    }

    @Test
    fun `rejects zero coordinates and too many photos`() {
        val errors = DraftValidator.validate(
            validInput().copy(latitude = 0.0, longitude = 0.0, photoCount = 4),
        )
        assertTrue(DraftField.LOCATION in errors)
        assertTrue(DraftField.PHOTOS in errors)
    }
}

class UrlResolverTest {
    @Test
    fun `builds api base with trailing slash`() {
        assertEquals("http://10.0.2.2:8000/api/v1/", UrlResolver.apiBaseUrl("http://10.0.2.2:8000"))
        assertEquals("http://10.0.2.2:8000/api/v1/", UrlResolver.apiBaseUrl("http://10.0.2.2:8000/"))
        assertEquals("http://10.0.2.2:8000/api/v1/", UrlResolver.apiBaseUrl("http://10.0.2.2:8000/api/v1"))
    }

    @Test
    fun `resolves relative media paths against origin`() {
        assertEquals(
            "http://localhost:8000/api/v1/media/abc",
            UrlResolver.resolve("http://localhost:8000", "/api/v1/media/abc"),
        )
        assertEquals(
            "http://localhost:8000/static/seed/toilet_metro.jpg",
            UrlResolver.resolve("http://localhost:8000/", "/static/seed/toilet_metro.jpg"),
        )
        assertEquals(
            "https://cdn.example.com/a.jpg",
            UrlResolver.resolve("http://localhost:8000", "https://cdn.example.com/a.jpg"),
        )
        assertNull(UrlResolver.resolve("http://localhost:8000", "  "))
    }
}

class CatalogsTest {
    @Test
    fun `catalogue mirrors the six manual categories`() {
        assertEquals(6, Catalogs.categories.size)
        assertEquals(
            listOf("overflowing_bin", "blocked_drain", "illegal_dumping", "road_damage", "public_toilet", "other"),
            Catalogs.categories.map { it.id },
        )
        assertTrue(Catalogs.categoryIds.contains("road_damage"))
    }

    @Test
    fun `server labels win and unknown ids are humanised`() {
        assertEquals("Overflowing garbage bin", Catalogs.categoryLabel("overflowing_bin"))
        assertEquals("Server label", Catalogs.categoryLabel("overflowing_bin", "Server label"))
        assertEquals("Something Else", Catalogs.categoryLabel("something_else"))
        assertEquals("Open", Catalogs.statusLabel("submitted"))
        assertEquals("In review", Catalogs.statusLabel("in_review"))
    }

    @Test
    fun `supports ten languages including Malayalam`() {
        assertEquals(10, Catalogs.languages.size)
        assertEquals("ml", Catalogs.languages.first { it.label == "Malayalam" }.code)
    }
}
