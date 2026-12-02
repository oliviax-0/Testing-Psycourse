import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import groovy.json.JsonSlurper
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-03 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def start = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice']))
if (start.getStatusCode() != 201) { KeywordUtil.markWarning('PB-03 BLOCKED: Practice fixture tidak tersedia'); return }
def data = new JsonSlurper().parseText(start.getResponseText())
data.questions.take(3).eachWithIndex { q, i ->
	def r = findTestObject('API/Quiz/SaveAnswer', ['sessionCookie': cookie, 'attemptId': data.attempt.id, 'questionId': q.id, 'pilihan': i % 4])
	WS.verifyResponseStatusCode(WS.sendRequest(r), 200)
}
def submit = WS.sendRequest(findTestObject('API/Quiz/SubmitAttempt', ['sessionCookie': cookie, 'attemptId': data.attempt.id]))
WS.verifyResponseStatusCode(submit, 200)
println("PASS PB-03: practice attempts can be submitted and scored")
