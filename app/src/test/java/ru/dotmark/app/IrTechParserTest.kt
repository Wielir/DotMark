package ru.dotmark.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.api.FlexibleParsers
import ru.dotmark.app.data.auth.IrTechAuthApi

class IrTechParserTest {

    @Test
    fun buildLoginUrlStripsMobileSuffix() {
        assertEquals(
            "https://sgo.prim-edu.ru/login?mobile&appVer=2.5.0",
            IrTechAuthApi.buildLoginUrl("https://sgo.prim-edu.ru/api/mobile")
        )
        assertEquals(
            "https://edu.admoblkaluga.ru:444/login?mobile&appVer=2.5.0",
            IrTechAuthApi.buildLoginUrl("https://edu.admoblkaluga.ru:444/api/mobile/")
        )
    }

    @Test
    fun extractPinFromDeeplinkHandlesAuthAndFallbackParams() {
        val rReal = IrTechAuthApi.extractPinFromDeeplink("irtech://mobile-app?pincode=341064&consent=false")
        assertNotNull(rReal)
        assertEquals("341064", rReal!!.pin)
        assertEquals(false, rReal.consent)

        val r1 = IrTechAuthApi.extractPinFromDeeplink("mobile-app://auth?auth=123456&consent=true")
        assertNotNull(r1)
        assertEquals("123456", r1!!.pin)
        assertTrue(r1.consent)

        val r2 = IrTechAuthApi.extractPinFromDeeplink("mobile-app://callback?code=ABC999&consent=false")
        assertNotNull(r2)
        assertEquals("ABC999", r2!!.pin)
        assertEquals(false, r2.consent)

        assertNull(IrTechAuthApi.extractPinFromDeeplink("https://example.com/hello"))
    }

    @Test
    fun parseEndPointsParsesRealSchema() {
        val sample = """
            {"index":0,"pageSize":1000,"totalPages":1,"totalItems":1,"items":[
                {"id":7,"serverId":"abc-123","name":"Калужская область","url":"https://edu.admoblkaluga.ru:444/api/mobile","moduleEvents":true,"modulePeriodEvents":false,"unavailable":false}
            ]}
        """.trimIndent()
        val list = IrTechAuthApi().parseEndPoints(sample)
        assertEquals(1, list.size)
        assertEquals("Калужская область", list[0].name)
        assertEquals(true, list[0].moduleEvents)
        assertEquals(false, list[0].modulePeriodEvents)
    }

    @Test
    fun decodeSpecialMarksMapsKnownCodes() {
        assertEquals("Осв" to true, FlexibleParsers.decodeSpecialMark("EXEMPT"))
        assertEquals("Зач" to true, FlexibleParsers.decodeSpecialMark("PASS"))
        assertEquals("Незач" to true, FlexibleParsers.decodeSpecialMark("FAIL"))
        assertEquals("н/а" to true, FlexibleParsers.decodeSpecialMark("NOTASSESSED"))
        assertEquals("5" to false, FlexibleParsers.decodeSpecialMark("5"))
        assertEquals("4" to false, FlexibleParsers.decodeSpecialMark("4.0"))
        assertEquals("3" to false, FlexibleParsers.decodeSpecialMark("3,0"))
        assertEquals("" to false, FlexibleParsers.decodeSpecialMark("POINTSSYSTEM"))
        assertEquals("" to false, FlexibleParsers.decodeSpecialMark("POINT"))
        assertEquals("" to false, FlexibleParsers.decodeSpecialMark("POINTS"))
    }

    @Test
    fun parseTotalsWithTermTotalsAndSubjectLookup() {
        val sample = """
            [{"subjectId":19530,"termTotals":[{"termId":24588,"termName":"1 четверть","mark":"5","averageMark":4.6}],"yearTotals":[]}]
        """.trimIndent()
        val totals = FlexibleParsers.parseTotals(sample, mapOf(19530 to "Биология"))
        assertEquals(1, totals.size)
        assertEquals("Биология", totals[0].subjectName)
        assertEquals(24588, totals[0].termId)
        assertEquals("5", totals[0].finalMark)
        assertEquals(4.6, totals[0].averageMark!!, 0.001)
    }

    @Test
    fun parsePeriodEventsParsesGradesAndHomework() {
        val sample = """
            {"events":[
                {"id":"e1","type":"HomeworkInfo","subjectName":"Физика","date":"2026-12-28","data":{"assignmentId":42,"assignmentName":"§23 №4"}},
                {"id":"e2","type":"ResultInfo","subjectName":"Алгебра","date":"2026-12-27","data":{"mark":"5","weight":2.0,"comment":"Отлично"}}
            ]}
        """.trimIndent()
        val events = FlexibleParsers.parsePeriodEvents(sample)
        assertEquals(2, events.size)
        assertEquals(DiaryEventType.HOMEWORK, events[0].type)
        assertEquals("§23 №4", events[0].text)
        assertEquals(DiaryEventType.GRADE, events[1].type)
        assertEquals("5", events[1].markValue)
        assertEquals(2.0, events[1].markWeight, 0.001)
    }

    @Test
    fun parseAssignmentsAsEventsFallbackWorks() {
        val sample = """
            [
                {"id":10,"subjectName":"История","assignmentName":"Читать §5","dueDate":"2026-12-29"},
                {"id":11,"subjectName":"Геометрия","assignmentName":"Тест","mark":"4","weight":1.5,"date":"2026-12-26"}
            ]
        """.trimIndent()
        val events = FlexibleParsers.parseAssignmentsAsEvents(sample)
        assertEquals(2, events.size)
        assertEquals(DiaryEventType.HOMEWORK, events[0].type)
        assertEquals(DiaryEventType.GRADE, events[1].type)
        assertEquals("4", events[1].markValue)
    }

    @Test
    fun parseUsersSupportsTopLevelArrayForStudentAndParent() {
        val studentArr = """
            [{"id":777,"firstName":"Александр","lastName":"Капранов","nickName":"alex","organizations":[{"organization":{"name":"Школа №1"}}]}]
        """.trimIndent()
        val ctx1 = FlexibleParsers.parseUsers(studentArr)
        assertEquals(1, ctx1.students.size)
        assertEquals(777, ctx1.students[0].id)
        assertEquals("Школа №1", ctx1.students[0].schoolName)

        val parentArr = """
            [{"id":100,"firstName":"Мария","children":[{"studentId":501,"firstName":"Иван","organizations":[{"organization":{"name":"Лицей"}}]}]}]
        """.trimIndent()
        val ctx2 = FlexibleParsers.parseUsers(parentArr)
        assertEquals(1, ctx2.students.size)
        assertEquals(501, ctx2.students[0].id)
        assertEquals(100, ctx2.students[0].userId)
    }

    @Test
    fun parseEducationLowercaseSchoolyear() {
        val sample = """[{"id":1,"schoolyear":{"id":2026,"name":"2026/2027"},"isCurrent":true}]"""
        assertEquals(2026, FlexibleParsers.parseEducationsSchoolYearId(sample))
    }

    @Test
    fun parsePeriodEventsNestedHomeworkAndResult() {
        val sample = """
            [
                {"id":"1","homework":{"subjectName":"Алгебра","assignmentName":"№ 100","assignmentDate":"2026-12-28","assignmentId":55}},
                {"id":"2","result":{"subjectName":"Физика","mark":"5","weight":2,"markDate":"2026-12-27","comment":"Молодец"}}
            ]
        """.trimIndent()
        val events = FlexibleParsers.parsePeriodEvents(sample)
        assertEquals(2, events.size)
        assertEquals(DiaryEventType.HOMEWORK, events[0].type)
        assertEquals("Алгебра", events[0].subjectName)
        assertEquals("№ 100", events[0].text)
        assertEquals("2026-12-28", events[0].date)
        assertEquals(DiaryEventType.GRADE, events[1].type)
        assertEquals("5", events[1].markValue)
        assertEquals("Молодец", events[1].comment)
    }

    @Test
    fun parseClassmeetingsDayGroupedFormat() {
        val sample = """
            [{"day":"2026-12-28T00:00:00","classmeetings":[
                {"id":99,"order":1,"subject":{"name":"Информатика"},"marks":[{"result":"5","weight":1}],"assignmentIds":[10,11]}
            ]}]
        """.trimIndent()
        val parsed = FlexibleParsers.parseClassmeetingsDetailed(sample)
        assertEquals(1, parsed.lessons.size)
        assertEquals("2026-12-28", parsed.lessons[0].date)
        assertEquals("Информатика", parsed.lessons[0].subjectName)
        assertEquals("5", parsed.lessons[0].marks[0].value)
        assertEquals(listOf(10, 11), parsed.assignmentIdsByLesson[99])
    }
}
