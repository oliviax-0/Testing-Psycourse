package qz

import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.testobject.impl.HttpTextBodyContent
import groovy.json.JsonOutput
import internal.GlobalVariable

class QzHelpers {
	static String loginCookie(String email, String password) {
		assert email
		assert password : 'Protected profile password is not set.'

		def request = findTestObject('API/Auth/Login', [
			'email': email,
			'password': password
		])
		request.setRestUrl(GlobalVariable.baseUrl + '/api/auth/login')
		request.setBodyContent(new HttpTextBodyContent(JsonOutput.toJson([email: email, password: password, rememberMe: false]), 'application/json', 'UTF-8'))
		def response = WS.sendRequest(request)
		WS.verifyResponseStatusCode(response, 200)

		def setCookie = response.getHeaderFields()
			.findAll { key, value -> key != null && key.equalsIgnoreCase('Set-Cookie') }
			.values()
			.flatten()

		def cookie = setCookie
			.collect { it.toString().split(';', 2)[0].trim() }
			.find { it.startsWith('psycourse_session=') }
		assert cookie != null : 'psycourse_session cookie not returned'
		return cookie
	}

	static def startAttempt(String cookie, String slug) {
		def request = findTestObject('API/Quiz/StartAttempt', [
			'sessionCookie': cookie,
			'slug': slug
		])
		return WS.sendRequest(request)
	}
}
