import SwiftUI
import UIKit

struct QuickLink: Identifiable, Codable, Hashable {
    var id = UUID()
    var name: String
    var url: String
    var requiresVpn: Bool
    var iconFileName: String?
}

@MainActor
final class QuickLinkStore: ObservableObject {
    static let shared = QuickLinkStore()

    @Published private(set) var items: [QuickLink]

    private let defaultsKey = "ios-quick-links-v1"
    private let directoryName = "QuickLinkIcons"
    /// 列表重算时直接命中内存缓存；未命中由 `loadIcon(for:)` 在后台读盘解码。
    private let iconCache = NSCache<NSString, UIImage>()

    private init() {
        items = Self.load(key: defaultsKey)
    }

    func add(name: String, url: String, requiresVpn: Bool, image: UIImage?) {
        var item = QuickLink(
            name: normalizedName(name),
            url: url.trimmingCharacters(in: .whitespacesAndNewlines),
            requiresVpn: requiresVpn
        )
        if let image {
            item.iconFileName = saveIcon(image, id: item.id)
        }
        items.append(item)
        persist()
    }

    func remove(_ item: QuickLink) {
        if let fileName = item.iconFileName {
            iconCache.removeObject(forKey: fileName as NSString)
            try? FileManager.default.removeItem(at: iconURL(fileName))
        }
        items.removeAll { $0.id == item.id }
        persist()
    }

    func update(
        _ item: QuickLink,
        name: String,
        url: String,
        requiresVpn: Bool,
        image: UIImage?,
        removeIcon: Bool = false
    ) {
        guard let index = items.firstIndex(where: { $0.id == item.id }) else { return }
        var updated = items[index]
        updated.name = normalizedName(name)
        updated.url = url.trimmingCharacters(in: .whitespacesAndNewlines)
        updated.requiresVpn = requiresVpn

        if let image {
            if let old = updated.iconFileName {
                iconCache.removeObject(forKey: old as NSString)
                try? FileManager.default.removeItem(at: iconURL(old))
            }
            updated.iconFileName = saveIcon(image, id: updated.id)
        } else if removeIcon {
            if let old = updated.iconFileName {
                iconCache.removeObject(forKey: old as NSString)
                try? FileManager.default.removeItem(at: iconURL(old))
            }
            updated.iconFileName = nil
        }
        items[index] = updated
        persist()
    }

    func move(from source: QuickLink, to target: QuickLink) {
        guard source != target,
              let from = items.firstIndex(of: source),
              let to = items.firstIndex(of: target) else { return }
        items.move(fromOffsets: IndexSet(integer: from), toOffset: to > from ? to + 1 : to)
        persist()
    }

    func icon(for item: QuickLink) -> UIImage? {
        guard let fileName = item.iconFileName else { return nil }
        if let cached = iconCache.object(forKey: fileName as NSString) {
            return cached
        }
        guard let image = UIImage(contentsOfFile: iconURL(fileName).path) else { return nil }
        iconCache.setObject(image, forKey: fileName as NSString)
        return image
    }

    /// 异步读取并解码图标。缓存命中时同步返回；未命中时避免在 SwiftUI body 里同步读盘。
    func loadIcon(for item: QuickLink) async -> UIImage? {
        guard let fileName = item.iconFileName else { return nil }
        let key = fileName as NSString
        if let cached = iconCache.object(forKey: key) {
            return cached
        }
        let path = iconURL(fileName).path
        let image = await Task.detached(priority: .userInitiated) { () -> UIImage? in
            guard let image = UIImage(contentsOfFile: path) else { return nil }
            return image.preparingForDisplay() ?? image
        }.value
        if let image {
            iconCache.setObject(image, forKey: key)
        }
        return image
    }

    func clear() {
        items = []
        iconCache.removeAllObjects()
        UserDefaults.standard.removeObject(forKey: defaultsKey)
        try? FileManager.default.removeItem(at: iconDirectory)
    }

    private func persist() {
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: defaultsKey)
        }
    }

    private func normalizedName(_ value: String) -> String {
        String(value.trimmingCharacters(in: .whitespacesAndNewlines).prefix(30))
    }

    private func saveIcon(_ image: UIImage, id: UUID) -> String? {
        guard image.size.width > 0, image.size.height > 0 else { return nil }
        try? FileManager.default.createDirectory(
            at: iconDirectory,
            withIntermediateDirectories: true,
            attributes: nil
        )
        let side: CGFloat = 256
        let scale = max(side / image.size.width, side / image.size.height)
        let scaledSize = CGSize(
            width: image.size.width * scale,
            height: image.size.height * scale
        )
        let renderer = UIGraphicsImageRenderer(size: CGSize(width: side, height: side))
        let cropped = renderer.image { _ in
            image.draw(in: CGRect(
                x: (side - scaledSize.width) / 2,
                y: (side - scaledSize.height) / 2,
                width: scaledSize.width,
                height: scaledSize.height
            ))
        }
        // 每次写入使用新文件名：替换图标后 `iconFileName` 变化，
        // 列表里的 `.task(id:)` 会重新加载，不会继续显示缓存里的旧图。
        let fileName = "\(id.uuidString)-\(UUID().uuidString).jpg"
        guard let data = cropped.jpegData(compressionQuality: 0.88) else { return nil }
        do {
            try data.write(to: iconURL(fileName), options: .atomic)
            return fileName
        } catch {
            return nil
        }
    }

    private var iconDirectory: URL {
        let base = FileManager.default.urls(
            for: .applicationSupportDirectory,
            in: .userDomainMask
        ).first ?? FileManager.default.temporaryDirectory
        return base.appendingPathComponent(directoryName, isDirectory: true)
    }

    private func iconURL(_ fileName: String) -> URL {
        iconDirectory.appendingPathComponent(fileName)
    }

    private static func load(key: String) -> [QuickLink] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let value = try? JSONDecoder().decode([QuickLink].self, from: data) else {
            return []
        }
        return value
    }
}
