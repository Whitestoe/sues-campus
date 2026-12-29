import ImageIO
import UIKit

enum ImageProcessingError: LocalizedError {
    case invalidImage
    case imageTooLarge
    case exportFailed

    var errorDescription: String? {
        switch self {
        case .invalidImage: L10n.text("无法识别这张图片")
        case .imageTooLarge: L10n.text("图片超过 30 MB 或压缩后仍超过 3 MB")
        case .exportFailed: L10n.text("图片处理失败，请换一张重试")
        }
    }
}

enum ImageProcessing {
    static func prepare(data: Data, maxEdge: CGFloat = 4_096) throws -> UIImage {
        guard !data.isEmpty else { throw ImageProcessingError.invalidImage }
        guard data.count <= 30 * 1_024 * 1_024 else {
            throw ImageProcessingError.imageTooLarge
        }
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else {
            throw ImageProcessingError.invalidImage
        }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: Int(maxEdge),
        ]
        guard let cgImage = CGImageSourceCreateThumbnailAtIndex(
            source,
            0,
            options as CFDictionary
        ) else {
            throw ImageProcessingError.invalidImage
        }
        return UIImage(cgImage: cgImage, scale: 1, orientation: .up)
    }

    static func compressedData(
        from image: UIImage,
        maxEdge: CGFloat = 2_048,
        maxBytes: Int = 3 * 1_024 * 1_024
    ) throws -> Data {
        let normalized = normalized(image, maxEdge: maxEdge)
        for quality in [0.82, 0.70, 0.58, 0.46] as [CGFloat] {
            guard let data = normalized.jpegData(compressionQuality: quality) else {
                throw ImageProcessingError.exportFailed
            }
            if data.count <= maxBytes {
                return data
            }
        }
        throw ImageProcessingError.imageTooLarge
    }

    static func normalized(_ image: UIImage, maxEdge: CGFloat) -> UIImage {
        let width = image.size.width
        let height = image.size.height
        guard width > 0, height > 0 else { return image }
        let scale = min(1, maxEdge / max(width, height))
        let target = CGSize(
            width: max(1, (width * scale).rounded()),
            height: max(1, (height * scale).rounded())
        )
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        // 保留 alpha：组件图片经常是透明 PNG，填充黑色会把它变成黑块。
        format.opaque = false
        return UIGraphicsImageRenderer(size: target, format: format).image { context in
            image.draw(in: CGRect(origin: .zero, size: target))
        }
    }
}
