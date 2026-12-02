import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import groovy.json.JsonSlurper
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-05 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def start = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice']))
if (start.getStatusCode() != 201) { KeywordUtil.markWarning('PB-05 BLOCKED: Practice fixture tidak tersedia'); return }
def data = new JsonSlurper().parseText(start.getResponseText())
def invalid = findTestObject('API/Quiz/SaveAnswer', ['sessionCookie': cookie, 'attemptId': data.attempt.id, 'questionId': data.questions[0].id, 'pilihan': 99])
def response = WS.sendRequest(invalid)
assert response.getStatusCode() in [400,409]
println("PASS PB-05: invalid choice rejected")
