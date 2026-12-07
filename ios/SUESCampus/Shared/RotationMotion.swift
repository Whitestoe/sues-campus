import SwiftUI

private struct RotationCardOffset: GeometryEffect {
    var progress: CGFloat
    let direction: CGFloat

    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(
            CGAffineTransform(translationX: direction * size.width * 0.33 * progress, y: 0)
        )
    }
}

enum RotationMotion {
    static let interval: TimeInterval = 4
    static let intervalNanoseconds: UInt64 = 4_000_000_000
    static let duration: TimeInterval = 0.52

    static func transition(reduceMotion: Bool) -> AnyTransition {
        if reduceMotion {
            return .opacity
        }
        return .asymmetric(
            insertion: .modifier(
                active: RotationCardOffset(progress: 1, direction: 1),
                identity: RotationCardOffset(progress: 0, direction: 1)
            ).combined(with: .opacity),
            removal: .modifier(
                active: RotationCardOffset(progress: 1, direction: -1),
                identity: RotationCardOffset(progress: 0, direction: -1)
            ).combined(with: .opacity)
        )
    }
}
