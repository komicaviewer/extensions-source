package com.twkevinzhang.newshub.extension.sora.komica.request

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Test

class SoraRequestBuilderTest {

    @Test
    fun `summary builder adds page_num only after the first page`() {
        val secondPage = SoraThreadSummariesRequestBuilder()
            .setUrl("https://gita.komica1.org/00b/pixmicat.php?mode=module".toHttpUrl())
            .setPage(2)
            .build()

        val firstPage = SoraThreadSummariesRequestBuilder()
            .setUrl(secondPage.url)
            .setPage(1)
            .build()

        assertEquals(
            "https://gita.komica1.org/00b/pixmicat.php?mode=module&page_num=2",
            secondPage.url.toString(),
        )
        assertEquals(
            "https://gita.komica1.org/00b/pixmicat.php?mode=module",
            firstPage.url.toString(),
        )
    }

    @Test
    fun `thread builder creates pixmicat endpoint from an explicit board URL`() {
        val request = SoraThreadRequestBuilder()
            .setUrl("https://example.org/board/".toHttpUrl())
            .setRes("12345")
            .setFragment("r67890")
            .build()

        assertEquals(
            "https://example.org/board/pixmicat.php?res=12345#r67890",
            request.url.toString(),
        )
    }

    @Test
    fun `threads listed from a category view link to the plain board thread`() {
        val category = "https://gaia.komica1.org/00b/pixmicat2.php?c=abc&page_num=2".toHttpUrl()
        val base = SoraThreadSummariesRequestParser()
            .req(Request.Builder().url(category).build())
            .baseUrl()

        val thread = SoraThreadRequestBuilder().setUrl(base).setRes("123").build()

        assertEquals("https://gaia.komica1.org/00b/pixmicat.php?res=123", thread.url.toString())
    }
}
