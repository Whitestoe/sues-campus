import SwiftUI

enum RotationMotion {
    static let interval: TimeInterval = 4
    static let intervalNanoseconds: UInt64 = 4_000_000_000
    static let duration: TimeInterval = 0.52

    static let transition = AnyTransition.asymmetric(
        insertion: .move(edge: .trailing).combined(with: .opacity),
        removal: .move(edge: .leading).combined(with: .opacity)
    )
}
