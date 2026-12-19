package de.luma

import de.luma.data.English
import de.luma.domain.*
import de.luma.grammar.*
import de.luma.studio.*
import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class GrammarStudioTest {
    private fun local(lang: String, text: String) = runBlocking { GrammarChecker().check(lang,text) }

    @Test fun grammarRangesAndCorrections() {
        for ((language,input,expected) in listOf(
            Triple("en","She work in a restaurant.","She works in a restaurant."),
            Triple("en","I went home. I go home yesterday.","I went home. I went home yesterday."),
            Triple("en","I have a apple.","I have an apple."),
            Triple("fr","Nous parle français.","Nous parlons français."),
            Triple("fr","Une pomme vert.","Une pomme verte."),
            Triple("fr","Elle est content.","Elle est contente."),
            Triple("fr","Le pomme.","La pomme."),
            Triple("fr","Bonjor, Luc !","Bonjour, Luc !"),
            Triple("en","My freind is here.","My friend is here.")
        )) {
            val result = local(language,input)
            assertTrue(input,result.issues.isNotEmpty())
            val issue = result.issues.first()
            assertEquals(input,expected,result.apply(input,issue,issue.corrections.first()))
            assertTrue(issue.explanation.isNotBlank())
            assertTrue(runCatching { result.apply(input+" ",issue,issue.corrections.first()) }.isFailure)
        }
    }

    @Test fun punctuationAndOptionalStyleDoNotChangeTaskMeaning() {
        val result = local("en","I want tea. Hello!!")
        assertTrue(result.issues.any { it.optional })
        assertTrue(result.issues.any { it.category == Category.PUNCTUATION })
        assertFalse(local("fr","Je veux un café.").issues.none { it.optional })
        val q = Exercise(Kind.SENTENCE,English.catalog().words.first(),"Übersetze","She likes apples.")
        assertTrue(local("en","She likes pears.").issues.isEmpty())
        assertEquals(Verdict.INCORRECT,q.assessment("She likes pears.")!!.verdict)
        assertEquals(Verdict.UNKNOWN,q.assessment("Is she here?")!!.verdict)
        assertEquals(Verdict.CORRECT,q.copy(solution = "I would like coffee.").assessment("Can I please have coffee?")!!.verdict)
        val french = q.copy(word = de.luma.course.Packs["de-fr"].trainer().words.first(),solution = "Je voudrais un café.")
        assertEquals(Verdict.CORRECT,french.assessment("Je voudrais commander un café.")!!.verdict)
        assertFalse(french.assessment("Je ne veux pas de café.")!!.correct == true)
    }

    @Test fun falsePositivesAndLimits() {
        for (text in listOf("I am like you.","She has a university degree.","I have a water bottle.","They work here."))
            assertTrue(text,local("en",text).issues.isEmpty())
        for (text in listOf("Le pantalon vous va.","Une livre.","Je suis ici.","Elle est contente."))
            assertTrue(text,local("fr",text).issues.isEmpty())
        assertNotNull(local("en","a".repeat(401)).notice)
        assertTrue(runCatching { local("fr","a".repeat(4001)) }.isFailure)
        val text = "She works here. ".repeat(250)
        val start = System.nanoTime()
        repeat(5) { assertTrue(local("en",text).issues.isEmpty()) }
        println("Studio 5 x 4000 chars ms=" + (System.nanoTime()-start)/1000000)
    }

    @Test fun localPreviewDoesNotWaitForExtraRules() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val preview = CompletableDeferred<GrammarCheckResult>()
        val extra = GrammarCheckProvider { _, input ->
            gate.await()
            GrammarCheckResult(input, emptyList(), "Zusatz")
        }
        val result = async { GrammarChecker().check("en","I have a apple.",extra) { preview.complete(it) } }
        val local = withTimeout(5000) { preview.await() }
        assertEquals("Luma offline",local.source)
        assertTrue(local.issues.any { issue -> issue.corrections.any { it.replacement == "an" } })
        assertFalse(result.isCompleted)
        gate.complete(Unit)
        assertEquals("Zusatz + Luma",result.await().source)
    }

    @Test fun anEmptyPreviewDoesNotAnnounceSuccessWhileWaiting() = runBlocking {
        val extra = GrammarCheckProvider { _, input -> GrammarCheckResult(input, emptyList(), "Zusatz") }
        var previewed = false
        val report = GrammarChecker().check("fr","Elle est ici.",extra) { previewed = true }
        assertFalse(previewed)
        assertEquals("Zusatz + Luma", report.source)
    }

    @Test fun noRequestUnlessSelectedAndFailureFallsBack() = runBlocking {
        var calls = 0
        val offlineServer = GrammarCheckProvider { _,_ -> calls++; throw IOException() }
        val checker = GrammarChecker()
        val local = checker.check("en","She work here.")
        assertEquals(0,calls)
        val result = checker.check("en","She work here.",offlineServer)
        assertEquals(1,calls)
        assertEquals(local.issues,result.issues)
        assertNotNull(result.notice)
    }

    @Test fun endpointAndResponseBoundaries() {
        for (address in listOf("http://server.test","https://api.languagetool.org","https://languagetool.org.",
            "https://a:b@server.test","https://server.test/?p=1","https://server.test/path","file:///tmp/x")) {
            assertTrue(address,runCatching { LanguageToolProvider(address) }.isFailure)
        }
        val provider = LanguageToolProvider("https://lt.example.com:8443")
        val response = """{"matches":[{"offset":4,"length":4,"rule":{"id":"HE_VERB_AGR","issueType":"grammar"},"replacements":[{"value":"works"}]}]}"""
        val result = provider.decode("en","She work.",response)
        val issue = result.issues.single()
        assertEquals("present",issue.rule)
        val spelling = response.replace("HE_VERB_AGR","MORFOLOGIK_RULE_EN_US").replace("grammar","misspelling")
        assertTrue(provider.decode("en","The grey bag.",spelling).issues.single().optional)
        val quote = response.replace("HE_VERB_AGR","AGREEMENT_POSTPONED_ADJ").replace("\"offset\":4","\"offset\":11").replace("\"length\":4","\"length\":5")
        assertTrue(provider.decode("fr","La cliente écrit « Bonjour ».",quote).issues.isEmpty())
        assertEquals("She works.",result.apply("She work.",issue,issue.corrections.first()))
        assertTrue(runCatching { provider.decode("en","Hi",response) }.isFailure)
        assertTrue(runCatching { provider.decode("en","Hi","{}") }.isFailure)
    }

    @Test fun localCoreHintsAreAdvisoryAndStaleReportsFallBack() = runBlocking {
        val text = "She work here."
        val raw = """{"matches":[{"offset":4,"length":4,"rule":{"id":"HE_VERB_AGR","issueType":"grammar"},"replacements":[{"value":"works"}]}]}"""
        val core = GrammarCheckProvider { language, input ->
            decodeMatches(language,input,raw).copy(source="Grammar Core offline")
        }
        val checker = GrammarChecker()
        val report = checker.check("en",text,core)
        assertEquals("Grammar Core offline + Luma",report.source)
        assertEquals("HE_VERB_AGR",report.issues.single().externalId)
        assertEquals("present",report.issues.single().rule)
        val stale = GrammarCheckProvider { _,_ -> report.copy(original="old") }
        val fallback = checker.check("en",text,stale)
        assertEquals("Luma offline",fallback.source)
        assertEquals(text,fallback.original)
        assertNotNull(fallback.notice)
    }
}
