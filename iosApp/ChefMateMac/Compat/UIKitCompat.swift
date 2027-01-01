import AppKit
import SwiftUI

// The few UIKit names the shared SwiftUI screens (iosApp/iosApp/Redesign) use, implemented on AppKit
// so those files compile unchanged into the Mac app. Compiled into ChefMateMac only.

typealias UIImage = NSImage
typealias UIApplication = NSApplication
typealias UIFont = NSFont
typealias UIColor = NSColor

// MARK: - Colors

extension NSColor {
    static var systemBackground: NSColor { .windowBackgroundColor }
    static var tertiaryLabel: NSColor { .tertiaryLabelColor }
    static var separator: NSColor { .separatorColor }
    static var secondarySystemBackground: NSColor { .quaternarySystemFill }

    /// UIKit's dynamic color initializer. `NSAppearance` stands in for `UITraitCollection`.
    convenience init(_ resolve: @escaping (NSAppearance) -> NSColor) {
        self.init(name: nil, dynamicProvider: resolve)
    }
}

extension NSAppearance {
    enum InterfaceStyle { case light, dark }

    var userInterfaceStyle: InterfaceStyle {
        bestMatch(from: [.aqua, .darkAqua]) == .darkAqua ? .dark : .light
    }
}

// MARK: - Application

extension NSApplication {
    /// Ends text editing, the Mac equivalent of putting the keyboard away.
    func dismissKeyboard() {
        keyWindow?.makeFirstResponder(nil)
    }
}

// MARK: - Images

extension Image {
    init(uiImage: NSImage) { self.init(nsImage: uiImage) }
}

extension NSImage {
    enum Orientation { case up, unknown }

    /// `NSImage` hides a photo's EXIF orientation, so callers that crop by pixel always redraw it.
    var imageOrientation: Orientation { .unknown }

    /// Pixels per point.
    var scale: CGFloat {
        let pixels = representations.map(\.pixelsWide).max() ?? 0
        return pixels > 0 && size.width > 0 ? CGFloat(pixels) / size.width : 1
    }

    var cgImage: CGImage? { cgImage(forProposedRect: nil, context: nil, hints: nil) }

    convenience init(cgImage: CGImage) {
        self.init(cgImage: cgImage, size: NSSize(width: cgImage.width, height: cgImage.height))
    }

    func jpegData(compressionQuality: CGFloat) -> Data? {
        let format = UIGraphicsImageRendererFormat()
        format.scale = scale
        return UIGraphicsImageRenderer(size: size, format: format)
            .jpegData(withCompressionQuality: compressionQuality) { _ in
                draw(in: CGRect(origin: .zero, size: size))
            }
    }

    /// A copy drawn to fit within `target`, like UIKit's.
    func preparingThumbnail(of target: CGSize) -> NSImage? {
        guard size.width > 0, size.height > 0 else { return nil }
        let ratio = min(target.width / size.width, target.height / size.height)
        let fitted = CGSize(width: size.width * ratio, height: size.height * ratio)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 2
        return UIGraphicsImageRenderer(size: fitted, format: format).image { _ in
            draw(in: CGRect(origin: .zero, size: fitted))
        }
    }
}

final class UIGraphicsImageRendererFormat {
    var scale: CGFloat = 1
}

/// Draws into a bitmap of exactly `size` × `format.scale` pixels.
final class UIGraphicsImageRenderer {
    private let size: CGSize
    private let scale: CGFloat

    init(size: CGSize, format: UIGraphicsImageRendererFormat) {
        self.size = size
        scale = format.scale
    }

    func image(actions: (NSGraphicsContext) -> Void) -> NSImage {
        let image = NSImage(size: size)
        if let bitmap = render(actions) { image.addRepresentation(bitmap) }
        return image
    }

    func jpegData(withCompressionQuality quality: CGFloat, actions: (NSGraphicsContext) -> Void) -> Data {
        render(actions)?.representation(using: .jpeg, properties: [.compressionFactor: quality]) ?? Data()
    }

    private func render(_ actions: (NSGraphicsContext) -> Void) -> NSBitmapImageRep? {
        guard let bitmap = NSBitmapImageRep(
            bitmapDataPlanes: nil,
            pixelsWide: max(1, Int((size.width * scale).rounded())),
            pixelsHigh: max(1, Int((size.height * scale).rounded())),
            bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false,
            colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0
        ) else { return nil }
        bitmap.size = size
        guard let context = NSGraphicsContext(bitmapImageRep: bitmap) else { return nil }
        NSGraphicsContext.saveGraphicsState()
        defer { NSGraphicsContext.restoreGraphicsState() }
        NSGraphicsContext.current = context
        context.imageInterpolation = .high
        actions(context)
        return bitmap
    }
}
