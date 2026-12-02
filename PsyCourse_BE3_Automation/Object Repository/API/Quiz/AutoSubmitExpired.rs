<?xml version="1.0" encoding="UTF-8"?>
<WebServiceRequestEntity>
   <description>Authorized internal POST /api/internal/quiz/auto-submit for test-fixture expiry</description>
   <name>AutoSubmitExpired</name>
   <tag></tag>
   <elementGuidId>6f1a7cb7-5c55-4a7b-a7c7-quizautosubmit</elementGuidId>
   <selectorMethod>BASIC</selectorMethod>
   <smartLocatorEnabled>false</smartLocatorEnabled>
   <useRalativeImagePath>false</useRalativeImagePath>
   <autoUpdateContent>true</autoUpdateContent>
   <connectionTimeout>-1</connectionTimeout>
   <followRedirects>false</followRedirects>
   <httpBody></httpBody>
   <httpBodyContent></httpBodyContent>
   <httpBodyType></httpBodyType>
   <httpHeaderProperties>
      <isSelected>true</isSelected>
      <matchCondition>equals</matchCondition>
      <name>Authorization</name>
      <type>Main</type>
      <value>Bearer ${schedulerSecret}</value>
      <webElementGuid>594ab498-5f61-4e3e-806f-9112685322d4</webElementGuid>
   </httpHeaderProperties>
   <katalonVersion>11.7.0</katalonVersion>
   <maxResponseSize>-1</maxResponseSize>
   <migratedVersion>5.4.1</migratedVersion>
   <path></path>
   <restRequestMethod>POST</restRequestMethod>
   <restUrl>http://localhost:3000/api/internal/quiz/auto-submit</restUrl>
   <serviceType>RESTful</serviceType>
   <soapBody></soapBody>
   <soapHeader></soapHeader>
   <soapRequestMethod></soapRequestMethod>
   <soapServiceEndpoint></soapServiceEndpoint>
   <soapServiceFunction></soapServiceFunction>
   <socketTimeout>-1</socketTimeout>
   <useServiceInfoFromWsdl>true</useServiceInfoFromWsdl>
   <variables>
      <defaultValue>''</defaultValue>
      <description>Protected internal scheduler secret</description>
      <id>f0e5e4a9-4bca-4ae8-a1d9-quizauto0001</id>
      <masked>false</masked>
      <name>schedulerSecret</name>
   </variables>
   <wsdlAddress></wsdlAddress>
</WebServiceRequestEntity>
