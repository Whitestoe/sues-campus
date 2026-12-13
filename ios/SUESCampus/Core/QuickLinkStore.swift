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
                try? FileManager.default.removeItem(at: iconURL(old))
            }
            updated.iconFileName = saveIcon(image, id: updated.id)
        } else if removeIcon {
            if let old = updated.iconFileName {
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
        return UIImage(contentsOfFile: iconURL(fileName).path)
    }

    func clear() {
        items = []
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
        let fileName = "\(id.uuidString).jpg"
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
