import qz.AccessAssertions

def test = new AccessAssertions()
try {
	test.open()
	def details = test.testDetails()
	test.requireAccount('free', details)
	test.verifyAccess(AccessAssertions.PRIMARY, false)
	test.verifyCourse(AccessAssertions.PRIMARY, false)
	test.verifyDeniedAttempt()
} finally {
	test.close()
}
