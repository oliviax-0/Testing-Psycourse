import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import groovy.json.JsonSlurper
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-02 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def start = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice']))
if (start.getStatusCode() != 201) { KeywordUtil.markWarning('PB-02 BLOCKED: Practice fixture tidak tersedia'); return }
def data = new JsonSlurper().parseText(start.getResponseText())
assert data.questions.size() >= 2
def first = findTestObject('API/Quiz/SaveAnswer', ['sessionCookie': cookie, 'attemptId': data.attempt.id, 'questionId': data.questions[0].id, 'pilihan': 0])
WS.verifyResponseStatusCode(WS.sendRequest(first), 200)
def get = WS.sendRequest(findTestObject('API/Quiz/GetAttempt', ['sessionCookie': cookie, 'attemptId': data.attempt.id]))
def fetched = new JsonSlurper().parseText(get.getResponseText())
assert fetched.answers.any { it.questionId == data.questions[0].id && it.pilihan == 0 }
println("PASS PB-02: practice answer persisted")
