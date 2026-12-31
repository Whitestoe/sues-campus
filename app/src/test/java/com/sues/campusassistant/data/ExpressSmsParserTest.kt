package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressCodeType
import com.sues.campusassistant.model.ExpressEntityStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressSmsParserTest {
    @Test
    fun parsesKnownSchoolPickupPatterns() {
        val messages = listOf(
            "【顺丰速运】您的包裹（尾号:0001）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1001取件，谢谢。",
            "【顺丰速运】您的包裹已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1002取件。有问题请联系顺丰小哥。",
            "【菜鸟驿站】您有1个包裹已到工技大三期菜鸟驿站，请凭11-2-1003取件",
            "【菜鸟驿站】请凭11-4-1004到工技大三期登灵超市旁菜鸟驿站取件，查询详情u.cainiao.com/example",
            "【韵达快递】请凭11-2-1005到工程大北门快递服务中心取件，地址：龙腾路333号。",
            "【申通快递】请凭11-7-1006到工程大北门快递服务中心取件，地址：龙腾路333号。",
            "【京东】取件通知，您的申通快递770000000000001已到代收点工程技术大学三期11号楼快递服务中心，请凭取件码11-6-10070取件",
            "【取件通知】您的中通快递75600000000001已到菜鸟驿站工技大三期菜鸟登灵超市旁沿河，请凭取件码11-5-1008取件",
            "【顺丰速运】您的包裹（尾号:0002）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1009取件，谢谢。",
            "【顺丰速运】您的包裹（尾号:0003）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1010取件，谢谢。",
            "【顺丰速运】您的包裹（尾号:0004）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1011取件，谢谢。",
            "【菜鸟驿站】您有1个包裹已到工技大三期登灵超市旁菜鸟驿站，请凭11-2-1012取件",
            "【菜鸟驿站】您有1个包裹已到工技大三期登灵超市旁菜鸟驿站，请凭11-5-1013取件。如需查询更多信息，点击u.cainiao.com/example",
        )

        val parcels = messages.mapIndexed { index, body ->
            requireNotNull(
                ExpressSmsParser.parse(
                    body = body,
                    receivedAt = 1_800_000_000_000L + index,
                )
            )
        }

        assertEquals("顺丰速运", parcels[0].courier)
        assertEquals("11-1-1001", parcels[0].pickupCode)
        assertEquals(ExpressCodeType.SHELF_CODE, parcels[0].codeType)
        assertEquals("19:30", parcels[0].deadline)
        assertTrue(parcels[0].location.contains("顺丰站点"))
        assertEquals("未知快递", parcels[2].courier)
        assertEquals("11-6-10070", parcels[6].pickupCode)
        assertEquals(ExpressCodeType.PICKUP_CODE, parcels[6].codeType)
        assertEquals("", parcels[6].shelfCode)
        assertEquals("申通快递", parcels[6].courier)
        assertEquals(ExpressCodeType.PICKUP_CODE, parcels[7].codeType)
        assertTrue(parcels[6].location.contains("快递服务中心"))
        assertEquals(13, parcels.size)
    }

    @Test
    fun parsesOtherSchoolCourierTemplatesFromRealInbox() {
        val cases = listOf(
            Triple(
                "【全递达】您好.您的京东快递已到工程大学北门快递中心.请凭E9228领取.工作时间7点-19点电话00000000000",
                "E9228",
                "京东物流",
            ),
            Triple(
                "【递管家】您的快递:*5221已到工程学院北门快递中心，请凭E6004前往人工货架领取，咨询快递员",
                "E6004",
                "未知快递",
            ),
            Triple(
                "【递管家】您的圆通速递:*1019已到工技大三期学生11号楼快递中心，请凭50-1-07010前往人工货架领取，咨询00000000000",
                "50-1-07010",
                "圆通速递",
            ),
            Triple(
                "【妈妈驿站】取货码17-14-0758，您有圆通快递包裹，已到工程大北门快递中心",
                "17-14-0758",
                "圆通速递",
            ),
        )

        cases.forEachIndexed { index, (body, code, courier) ->
            val parcel = requireNotNull(
                ExpressSmsParser.parse(body, receivedAt = 1_800_000_000_000L + index)
            ) { "failed to parse: $body" }
            assertEquals(code, parcel.pickupCode)
            assertEquals(
                if (index == 3) ExpressCodeType.PICKUP_CODE else ExpressCodeType.SHELF_CODE,
                parcel.codeType,
            )
            assertEquals(courier, parcel.courier)
            assertTrue(parcel.location.isNotBlank())
            assertTrue("unexpected location: ${parcel.location}", parcel.location.length < 40)
        }

        val fullDelivery = requireNotNull(
            ExpressSmsParser.parse(cases[0].first, receivedAt = 1_800_000_000_000L)
        )
        assertEquals("工程大学北门快递中心", fullDelivery.location)
        assertEquals("全递达", fullDelivery.source)
    }

    @Test
    fun ignoresPrivacyNumberAsPickupCredential() {
        assertNull(
            ExpressSmsParser.parse(
                body = "【取件通知】您的中通快递75600000000001已到菜鸟驿站工技大三期菜鸟登灵超市旁沿河，请凭隐私号13800000000取件",
                receivedAt = 1_800_000_000_000L,
            ),
        )
    }

    @Test
    fun keepsActualPickupCodeWhenPrivacyNumberIsAlsoPresent() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【菜鸟驿站】您的包裹已到工技大三期菜鸟驿站，取件码：11-1-1101，隐私号13800000000。",
                receivedAt = 1_800_000_000_000L,
            )
        )

        assertEquals("11-1-1101", parcel.pickupCode)
        assertEquals(ExpressCodeType.PICKUP_CODE, parcel.codeType)
        assertEquals("工技大三期菜鸟驿站", parcel.location)
        assertEquals("", parcel.shelfCode)
    }

    @Test
    fun parsesMultipleParcelsFromOneSms() {
        val sharedPickupContext = ExpressSmsParser.parseAll(
            body = "【菜鸟驿站】您有2个包裹已到工技大三期菜鸟驿站，请凭11-1-2001、11-1-2002取件",
            receivedAt = 1_800_000_000_000L,
        )
        assertEquals(listOf("11-1-2001", "11-1-2002"), sharedPickupContext.map { it.pickupCode })
        assertEquals(
            listOf(ExpressCodeType.SHELF_CODE, ExpressCodeType.SHELF_CODE),
            sharedPickupContext.map { it.codeType },
        )
        assertEquals(2, sharedPickupContext.map { it.id }.toSet().size)
        assertTrue(sharedPickupContext.all { it.location == "工技大三期菜鸟驿站" })
        assertTrue(sharedPickupContext.all { it.source == "菜鸟驿站" })
        assertEquals(
            "11-1-2001",
            requireNotNull(
                ExpressSmsParser.parse(
                    "【菜鸟驿站】您有2个包裹已到工技大三期菜鸟驿站，请凭11-1-2001、11-1-2002取件",
                    1_800_000_000_000L,
                )
            ).pickupCode,
        )

        val explicitPickupCodes = ExpressSmsParser.parseAll(
            body = "【菜鸟驿站】您有2个包裹已到工技大三期登灵超市旁菜鸟驿站，取件码：11-2-2003，11-2-2004，请及时取件",
            receivedAt = 1_800_000_000_001L,
        )
        assertEquals(listOf("11-2-2003", "11-2-2004"), explicitPickupCodes.map { it.pickupCode })
        assertTrue(explicitPickupCodes.all { it.codeType == ExpressCodeType.PICKUP_CODE })
        assertTrue(
            explicitPickupCodes.all { it.location == "工技大三期登灵超市旁菜鸟驿站" }
        )

        val destinationOnly = ExpressSmsParser.parseAll(
            body = "【菜鸟驿站】请凭11-1-2005、11-1-2006到工技大三期菜鸟驿站取件",
            receivedAt = 1_800_000_000_002L,
        )
        assertEquals(listOf("11-1-2005", "11-1-2006"), destinationOnly.map { it.pickupCode })
        assertTrue(destinationOnly.all { it.location == "工技大三期菜鸟驿站" })
        assertTrue(destinationOnly.all { it.codeType == ExpressCodeType.SHELF_CODE })

        val numberedWithDeadline = ExpressSmsParser.parseAll(
            body = "【菜鸟驿站】您的2个包裹已到工技大三期菜鸟驿站，取件码：1、11-1-2007；2、11-1-2008，请于20:00前取件",
            receivedAt = 1_800_000_000_003L,
        )
        assertEquals(listOf("11-1-2007", "11-1-2008"), numberedWithDeadline.map { it.pickupCode })
        assertTrue(numberedWithDeadline.all { it.deadline == "20:00" })
        assertTrue(numberedWithDeadline.all { it.codeType == ExpressCodeType.PICKUP_CODE })

        val repeatedKeyword = ExpressSmsParser.parseAll(
            body = "【菜鸟驿站】您的2个包裹已到工技大三期菜鸟驿站，取件码：12345678，另有1个包裹取件码87654321",
            receivedAt = 1_800_000_000_004L,
        )
        assertEquals(listOf("12345678", "87654321"), repeatedKeyword.map { it.pickupCode })

        val withPhoneNumber = ExpressSmsParser.parseAll(
            body = "【菜鸟驿站】您的2个包裹已到工技大三期菜鸟驿站，取件码：11-1-2009、11-1-2010，咨询电话13800000000",
            receivedAt = 1_800_000_000_005L,
        )
        assertEquals(listOf("11-1-2009", "11-1-2010"), withPhoneNumber.map { it.pickupCode })
    }

    @Test
    fun privacyNumbersAreNeverPickupCredentials() {
        val incompleteMessages = listOf(
            "【菜鸟驿站】您的中通快递已到工技大三期菜鸟驿站，隐私号13800000000已绑定，取件请咨询工作人员。",
            "【菜鸟驿站】您的中通快递已到工技大三期菜鸟驿站，请凭隐私号13800000000联系工作人员，取件请咨询。",
        )

        incompleteMessages.forEach { body ->
            assertNull(ExpressSmsParser.parse(body, receivedAt = 1_800_000_000_000L))
        }
        assertNull(
            ExpressSmsParser.parse(
                "【取件通知】您的中通快递已到菜鸟驿站工技大三期菜鸟登灵超市旁沿河，请凭验证码13800000000取件。",
                receivedAt = 1_800_000_000_000L,
            )
        )
    }

    @Test
    fun ignoresSchoolMessagesWithoutPickupCode() {
        val noCodeMessages = listOf(
            "【京东物流】您的快递尾号0002，已存放至指定地点，请在京东快递小程序查看图片，联系电话已脱敏，请您及时取件。",
            "【京东物流】您的运单尾号为0002的快递已由客户指定地点代收-北门京东快递，查询取件码联系快递员谢谢。",
            "【取件通知】您的中通快递已到菜鸟驿站工技大三期登灵超市旁，请凭隐私号已脱敏取件。",
        )

        noCodeMessages.forEach { body ->
            assertTrue(
                "没有主取件凭证的短信不应进入待取列表：$body",
                ExpressSmsParser.parseAll(body, 1_800_000_000_000L).isEmpty(),
            )
        }
    }

    @Test
    fun rejectsPickupMessagesForUnknownOffCampusLocations() {
        assertNull(
            ExpressSmsParser.parse(
                body = "【菜鸟驿站】您有包裹已到某小区菜鸟驿站，请凭1-2-3456取件",
                receivedAt = 1_800_000_000_000L,
            )
        )
    }

    @Test
    fun campusEvidencedUnknownLocationIsAcceptedAsPending() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【飞马快运】您的快递已到东区新驿站，请凭取件码A1-2003取件。地址：龙腾路333号。",
                receivedAt = 1_800_000_000_000L,
            )
        )

        assertEquals("东区新驿站", parcel.location)
        assertEquals(ExpressEntityStatus.NEW, parcel.locationStatus)
        assertTrue(parcel.needsConfirmation)
    }

    @Test
    fun unknownCourierDoesNotBlockCampusEvidencedNewLocation() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【取件助手】您的包裹已到工程大东区新驿站，请凭取件码K-3301取件。",
                receivedAt = 1_800_000_000_000L,
            )
        )

        assertEquals("未知快递", parcel.courier)
        assertEquals(ExpressEntityStatus.UNKNOWN, parcel.courierStatus)
        assertEquals("工程大东区新驿站", parcel.location)
        assertEquals(ExpressEntityStatus.NEW, parcel.locationStatus)
        assertTrue(parcel.needsConfirmation)
    }

    @Test
    fun knownLocationAcceptsNewCarrierAndUnseenPickupCodeFormat() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【德邦快递】您有一件快递已到工技大三期菜鸟驿站，取件码：Z9-42，请及时领取。",
                receivedAt = 1_800_000_000_000L,
            )
        )

        assertEquals("德邦快递", parcel.courier)
        assertEquals(ExpressEntityStatus.NEW, parcel.courierStatus)
        assertEquals("工技大三期菜鸟驿站", parcel.location)
        assertEquals(ExpressEntityStatus.KNOWN, parcel.locationStatus)
        assertEquals("Z9-42", parcel.pickupCode)
        assertEquals(ExpressCodeType.PICKUP_CODE, parcel.codeType)
        assertFalse(parcel.needsConfirmation)
    }

    @Test
    fun mergesShelfCodeWithPrimaryPickupCode() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【菜鸟驿站】您的包裹已到工技大三期菜鸟驿站，取件码：12345678，货架号：A3-2，请及时取件。",
                receivedAt = 1_800_000_000_000L,
            )
        )

        assertEquals("12345678", parcel.pickupCode)
        assertEquals(ExpressCodeType.PICKUP_CODE, parcel.codeType)
        assertEquals("A3-2", parcel.shelfCode)
        assertFalse(parcel.needsConfirmation)

        val shelfOnly = requireNotNull(
            ExpressSmsParser.parse(
                body = "【菜鸟驿站】您的包裹已到工技大三期菜鸟驿站，货架号：A3-2，请及时领取。",
                receivedAt = 1_800_000_000_001L,
            )
        )
        assertEquals("A3-2", shelfOnly.pickupCode)
        assertEquals("A3-2", shelfOnly.shelfCode)
        assertEquals(ExpressCodeType.SHELF_CODE, shelfOnly.codeType)
    }

    @Test
    fun schoolAliasesOnlyUseSpecificCampusEvidence() {
        assertTrue(ExpressSchoolAliases.markers.isNotEmpty())
        assertTrue(
            ExpressSchoolAliases.markers.all { marker ->
                marker.isNotBlank() &&
                    ExpressSchoolAliases.matches("通知：$marker 驿站")
            }
        )
        assertFalse(
            ExpressSchoolAliases.matches(
                "【中通快递】您的包裹已到上海对外经贸大学北门快递站，请凭取件码A1-2001取件。"
            )
        )
        assertTrue(
            ExpressSchoolAliases.matches(
                "【中通快递】您的包裹已到松江工技大北门快递中心，请凭取件码A1-2001取件。"
            )
        )
    }

    @Test
    fun boundsLocationAndDoesNotTreatTrackingNumbersAsPickupCredentials() {
        val bounded = requireNotNull(
            ExpressSmsParser.parse(
                body = "【菜鸟驿站】您的包裹已到工技大三期菜鸟驿站凭11-1-2101取件",
                receivedAt = 1_800_000_000_000L,
            )
        )
        assertEquals("工技大三期菜鸟驿站", bounded.location)
        assertEquals("11-1-2101", bounded.pickupCode)

        val oversized = "【菜鸟驿站】您的包裹已到工技大三期菜鸟驿站" +
            "超".repeat(70) +
            "，请凭11-1-2102取件"
        val oversizedParcel = requireNotNull(
            ExpressSmsParser.parseAll(oversized, 1_800_000_000_001L).singleOrNull()
        )
        assertEquals("工技大三期菜鸟驿站", oversizedParcel.location)
        assertEquals("11-1-2102", oversizedParcel.pickupCode)
        assertEquals(ExpressEntityStatus.KNOWN, oversizedParcel.locationStatus)

        val withTrackingNumber = "【取件通知】您的中通快递75600000000099已到" +
            "菜鸟驿站工技大三期驿站75600000000099，请凭11-1-2102取件"
        val trackingParcel = requireNotNull(
            ExpressSmsParser.parseAll(withTrackingNumber, 1_800_000_000_002L).singleOrNull()
        )
        assertEquals("工技大三期菜鸟驿站", trackingParcel.location)
        assertEquals("11-1-2102", trackingParcel.pickupCode)
        assertEquals(ExpressCodeType.SHELF_CODE, trackingParcel.codeType)
        assertFalse(trackingParcel.needsConfirmation)

        val withPickupCodeInLocation = "【菜鸟驿站】您的包裹已到" +
            "工技大三期菜鸟驿站11-1-2103，请凭11-1-2103取件"
        val codeInLocationParcel = requireNotNull(
            ExpressSmsParser.parseAll(withPickupCodeInLocation, 1_800_000_000_003L).singleOrNull()
        )
        assertEquals("工技大三期菜鸟驿站", codeInLocationParcel.location)
        assertEquals("11-1-2103", codeInLocationParcel.pickupCode)
        assertEquals(ExpressEntityStatus.KNOWN, codeInLocationParcel.locationStatus)
    }

    @Test
    fun recipientSuffixSeparatesParcelsSharingPickupCodeAndLocation() {
        val first = requireNotNull(
            ExpressSmsParser.parse(
                body = "【顺丰速运】您的包裹（尾号:7654）已到工程大三期十一号楼顺丰站点，请于19:30前凭35-2-1085取件，谢谢。",
                receivedAt = 1_800_000_000_000L,
            )
        )
        val second = requireNotNull(
            ExpressSmsParser.parse(
                body = "【顺丰速运】您的包裹（尾号:8263）已到工程大三期十一号楼顺丰站点，请于19:30前凭35-2-1085取件，谢谢。",
                receivedAt = 1_800_000_000_001L,
            )
        )
        val unnamed = requireNotNull(
            ExpressSmsParser.parse(
                body = "【顺丰速运】您的包裹已到工程大三期十一号楼顺丰站点，请于19:30前凭35-2-1085取件，谢谢。",
                receivedAt = 1_800_000_000_002L,
            )
        )

        assertEquals("7654", first.recipientSuffix)
        assertEquals("8263", second.recipientSuffix)
        assertEquals("", unnamed.recipientSuffix)
        assertNotEquals(first.id, second.id)
        assertEquals(
            first.id,
            ExpressSmsParser.parse(
                body = "【顺丰速运】您的包裹（手机号后四位：7654）已到工程大三期十一号楼顺丰站点，请于19:30前凭35-2-1085取件，谢谢。",
                receivedAt = 1_800_000_000_003L,
            )?.id,
        )

        val trackingSuffix = requireNotNull(
            ExpressSmsParser.parse(
                body = "【顺丰速运】您的快件运单尾号:1234已到工程大三期十一号楼顺丰站点，请于19:30前凭35-2-1085取件，谢谢。",
                receivedAt = 1_800_000_000_004L,
            )
        )
        assertEquals("", trackingSuffix.recipientSuffix)
    }

    @Test
    fun knownLocationDoesNotNeedConfirmationEvenWithUnknownCourierOrSource() {
        val known = requireNotNull(
            ExpressSmsParser.parse(
                body = "【顺丰速运】您的包裹已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-3001取件。",
                receivedAt = 1_800_000_000_000L,
            )
        )
        assertFalse(known.needsConfirmation)

        val unknownCourier = requireNotNull(
            ExpressSmsParser.parse(
                body = "【递管家】您的快递:*5221已到工程学院北门快递中心，请凭E6004前往人工货架领取，咨询快递员",
                receivedAt = 1_800_000_000_001L,
            )
        )
        assertEquals("未知快递", unknownCourier.courier)
        assertFalse(unknownCourier.needsConfirmation)

        val missingSource = requireNotNull(
            ExpressSmsParser.parse(
                body = "您的包裹已到工技大三期菜鸟驿站，请凭11-1-3002取件",
                receivedAt = 1_800_000_000_002L,
            )
        )
        assertEquals("", missingSource.source)
        assertFalse(missingSource.needsConfirmation)
    }
}
