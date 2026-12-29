import SwiftUI
import UIKit

struct ImageCropRequest: Identifiable {
    let id = UUID()
    let image: UIImage
    let aspectRatio: CGFloat
    let title: String
    let instruction: String

    static func background(_ image: UIImage, aspectRatio: CGFloat) -> ImageCropRequest {
        ImageCropRequest(
            image: image,
            aspectRatio: aspectRatio,
            title: L10n.text("调整背景范围"),
            instruction: L10n.text("裁切框比例固定；拖动图片调整位置，双指缩放")
        )
    }

    static func shortcutIcon(_ image: UIImage) -> ImageCropRequest {
        ImageCropRequest(
            image: image,
            aspectRatio: 1,
            title: L10n.text("裁剪网站图标"),
            instruction: L10n.text("拖动并缩放图片，保留方形图标区域")
        )
    }
}

struct ImageCropView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let request: ImageCropRequest
    let onCropped: (UIImage) -> Void

    @State private var scale: CGFloat = 1
    @State private var lastScale: CGFloat = 1
    @State private var offset = CGSize.zero
    @State private var lastOffset = CGSize.zero
    @State private var actualCropSize = CGSize.zero
    @State private var errorMessage = ""

    var body: some View {
        NavigationStack {
            GeometryReader { proxy in
                VStack(spacing: 14) {
                    Text(request.instruction)
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .center)

                    GeometryReader { cropProxy in
                        cropCanvas(size: cropProxy.size)
                            .onAppear {
                                actualCropSize = cropProxy.size
                            }
                            .onChange(of: cropProxy.size) { _, size in
                                actualCropSize = size
                                offset = clampedOffset(offset, scale: scale, cropSize: size)
                                lastOffset = offset
                            }
                    }
                    .aspectRatio(request.aspectRatio, contentMode: .fit)
                    .frame(maxWidth: max(120, min(proxy.size.width - 32, 520)))
                    .frame(maxHeight: max(120, proxy.size.height - 112))
                    .clipShape(RoundedRectangle(cornerRadius: DesignTokens.Radius.card))
                    .overlay {
                        RoundedRectangle(cornerRadius: DesignTokens.Radius.card)
                            .stroke(AppTheme.outline, lineWidth: 1)
                    }

                    HStack(spacing: 10) {
                        Image(systemName: "minus.magnifyingglass")
                            .foregroundStyle(AppTheme.textSecondary)
                        Slider(
                            value: Binding(
                                get: { scale },
                                set: { next in
                                    scale = min(max(next, 1), 4)
                                    offset = clampedOffset(
                                        offset,
                                        scale: scale,
                                        cropSize: actualCropSize
                                    )
                                    lastScale = scale
                                    lastOffset = offset
                                }
                            ),
                            in: 1...4
                        )
                        .tint(AppTheme.accent)
                        Image(systemName: "plus.magnifyingglass")
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    .frame(maxWidth: max(120, min(proxy.size.width - 32, 520)))

                    if !errorMessage.isEmpty {
                        Text(errorMessage)
                            .font(.caption)
                            .foregroundStyle(AppTheme.danger)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(AppearanceBackgroundView())
            .navigationTitle(request.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("完成") {
                        guard actualCropSize.width > 0,
                              let cropped = croppedImage(cropSize: actualCropSize) else {
                            errorMessage = L10n.text("裁切失败，请重试")
                            return
                        }
                        onCropped(cropped)
                        dismiss()
                    }
                    .fontWeight(.semibold)
                }
            }
        }
        .tint(AppTheme.accent)
        .preferredColorScheme(.dark)
    }

    private func cropCanvas(size: CGSize) -> some View {
        let display = displaySize(for: size)
        return ZStack {
            AppTheme.surface

            Image(uiImage: request.image)
                .resizable()
                .frame(width: display.width, height: display.height)
                .offset(offset)
                .gesture(
                    SimultaneousGesture(
                        DragGesture(minimumDistance: 0)
                            .onChanged { value in
                                offset = clampedOffset(
                                    CGSize(
                                        width: lastOffset.width + value.translation.width,
                                        height: lastOffset.height + value.translation.height
                                    ),
                                    scale: scale,
                                    cropSize: size
                                )
                            }
                            .onEnded { _ in
                                lastOffset = offset
                            },
                        MagnificationGesture()
                            .onChanged { value in
                                scale = min(max(lastScale * value, 1), 4)
                                offset = clampedOffset(offset, scale: scale, cropSize: size)
                            }
                            .onEnded { _ in
                                lastScale = scale
                                lastOffset = offset
                            }
                    )
                )
                .onTapGesture(count: 2) {
                    withAnimation(
                        reduceMotion
                            ? nil
                            : .timingCurve(
                                0.2, 0, 0, 1,
                                duration: DesignTokens.Motion.short
                            )
                    ) {
                        scale = 1
                        lastScale = 1
                        offset = .zero
                        lastOffset = .zero
                    }
                }
                .clipped()

            cropGrid
                .allowsHitTesting(false)

            VStack {
                Spacer()
                Text("双击图片恢复居中")
                    .font(.caption)
                    .foregroundStyle(.white.opacity(0.82))
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(.black.opacity(0.46), in: Capsule())
                    .padding(10)
            }
            .allowsHitTesting(false)
        }
    }

    private var cropGrid: some View {
        GeometryReader { proxy in
            Path { path in
                let width = proxy.size.width
                let height = proxy.size.height
                for index in 1...2 {
                    let x = width * CGFloat(index) / 3
                    path.move(to: CGPoint(x: x, y: 0))
                    path.addLine(to: CGPoint(x: x, y: height))
                    let y = height * CGFloat(index) / 3
                    path.move(to: CGPoint(x: 0, y: y))
                    path.addLine(to: CGPoint(x: width, y: y))
                }
            }
            .stroke(.white.opacity(0.52), lineWidth: 0.7)
            .overlay {
                RoundedRectangle(cornerRadius: DesignTokens.Radius.card)
                    .stroke(AppTheme.accent.opacity(0.9), lineWidth: 2)
            }
        }
    }

    private func displaySize(for cropSize: CGSize) -> CGSize {
        guard request.image.size.width > 0, request.image.size.height > 0 else {
            return cropSize
        }
        let base = max(
            cropSize.width / request.image.size.width,
            cropSize.height / request.image.size.height
        )
        return CGSize(
            width: request.image.size.width * base * scale,
            height: request.image.size.height * base * scale
        )
    }

    private func clampedOffset(
        _ proposed: CGSize,
        scale: CGFloat,
        cropSize: CGSize
    ) -> CGSize {
        let display = displaySize(for: cropSize, scale: scale)
        let maxX = max(0, (display.width - cropSize.width) / 2)
        let maxY = max(0, (display.height - cropSize.height) / 2)
        return CGSize(
            width: min(max(proposed.width, -maxX), maxX),
            height: min(max(proposed.height, -maxY), maxY)
        )
    }

    private func displaySize(for cropSize: CGSize, scale: CGFloat) -> CGSize {
        guard request.image.size.width > 0, request.image.size.height > 0 else {
            return cropSize
        }
        let base = max(
            cropSize.width / request.image.size.width,
            cropSize.height / request.image.size.height
        )
        return CGSize(
            width: request.image.size.width * base * scale,
            height: request.image.size.height * base * scale
        )
    }

    private func croppedImage(cropSize: CGSize) -> UIImage? {
        guard let cgImage = request.image.cgImage else { return nil }
        let display = displaySize(for: cropSize)
        guard display.width > 0, display.height > 0 else { return nil }
        let pixelWidth = CGFloat(cgImage.width)
        let pixelHeight = CGFloat(cgImage.height)
        let originX = (cropSize.width - display.width) / 2 + offset.width
        let originY = (cropSize.height - display.height) / 2 + offset.height
        let sourceX = max(0, -originX / display.width * pixelWidth)
        let sourceY = max(0, -originY / display.height * pixelHeight)
        let sourceWidth = min(
            pixelWidth - sourceX,
            cropSize.width / display.width * pixelWidth
        )
        let sourceHeight = min(
            pixelHeight - sourceY,
            cropSize.height / display.height * pixelHeight
        )
        guard sourceWidth >= 1, sourceHeight >= 1 else { return nil }
        let fullRect = CGRect(x: 0, y: 0, width: pixelWidth, height: pixelHeight)
        let requested = CGRect(
            x: sourceX,
            y: sourceY,
            width: sourceWidth,
            height: sourceHeight
        ).integral.intersection(fullRect)
        guard requested.width >= 1, requested.height >= 1,
              let cropped = cgImage.cropping(to: requested) else {
            return nil
        }
        return UIImage(cgImage: cropped, scale: 1, orientation: .up)
    }
}
