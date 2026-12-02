import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import groovy.json.JsonSlurper
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-09 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def start = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice']))
if (start.getStatusCode() != 201) { KeywordUtil.markWarning('PB-09 BLOCKED: Practice fixture tidak tersedia'); return }
def data = new JsonSlurper().parseText(start.getResponseText())
def request = findTestObject('API/Quiz/SaveAnswer', ['sessionCookie': cookie, 'attemptId': data.attempt.id, 'questionId': data.questions[0].id, 'pilihan': 0])
3.times { WS.verifyResponseStatusCode(WS.sendRequest(request), 200) }
def get = WS.sendRequest(findTestObject('API/Quiz/GetAttempt', ['sessionCookie': cookie, 'attemptId': data.attempt.id]))
def fetched = new JsonSlurper().parseText(get.getResponseText())
assert fetched.answers.count { it.questionId == data.questions[0].id } == 1
println("PASS PB-09: repeated answer uses one upsert record")
