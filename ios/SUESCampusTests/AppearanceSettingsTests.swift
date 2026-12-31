import XCTest
@testable import SUESCampus

final class AppearanceSettingsTests: XCTestCase {
    func testBackgroundScrimDefaultsToAndroidValue() {
        let settings = AppearanceSettings()

        XCTAssertEqual(settings.backgroundScrim, 0.48, accuracy: 0.0001)
        XCTAssertEqual(AppearanceSettings.minimumBackgroundScrim, 0.24, accuracy: 0.0001)
    }

    func testLegacySettingsWithoutScrimUseNewDefault() throws {
        let data = try JSONSerialization.data(withJSONObject: ["schemaVersion": 1])
        let settings = try JSONDecoder().decode(AppearanceSettings.self, from: data)

        XCTAssertEqual(settings.backgroundScrim, 0.48, accuracy: 0.0001)
    }

    func testBackgroundScrimIsClampedAndValidValueRoundTrips() throws {
        var settings = AppearanceSettings()
        settings.backgroundScrim = 0.1
        XCTAssertEqual(
            settings.normalized().backgroundScrim,
            AppearanceSettings.minimumBackgroundScrim,
            accuracy: 0.0001
        )

        settings.backgroundScrim = 1.5
        XCTAssertEqual(settings.normalized().backgroundScrim, 1, accuracy: 0.0001)

        settings.backgroundScrim = 0.37
        let decoded = try JSONDecoder().decode(
            AppearanceSettings.self,
            from: JSONEncoder().encode(settings)
        )
        XCTAssertEqual(decoded.backgroundScrim, 0.37, accuracy: 0.0001)
    }

    func testNonFiniteBackgroundScrimFallsBackToDefault() {
        var settings = AppearanceSettings()
        settings.backgroundScrim = .nan

        XCTAssertEqual(settings.normalized().backgroundScrim, 0.48, accuracy: 0.0001)
    }
}
