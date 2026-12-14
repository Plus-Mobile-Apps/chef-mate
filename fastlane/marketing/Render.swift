// Renders App Store marketing images: headline, device screenshot and feature pills on the
// Chef Mate brand background (colours from the app icon).
//
//   swift fastlane/marketing/Render.swift <screenshots dir> <output dir> <captions.json>
//
// Usually run through `fastlane ios marketing_screenshots`. Each output keeps the exact pixel
// size of its source capture, so iPhone 6.9" (1320x2868) and iPad 13" (2064x2752) captures come
// out at the sizes App Store Connect accepts.

import AppKit
import SwiftUI

// MARK: Brand

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }

    static let brandNavy = Color(hex: 0x0F1A44)
    static let brandBlue = Color(hex: 0x2F57C6)
    static let brandPeriwinkle = Color(hex: 0xC3CFF7)
    static let brandBezel = Color(hex: 0x0B1233)
}

// MARK: Config

struct Page: Decodable {
    let screenshot: String
    let eyebrow: String?
    let headline: String
    let pills: [String]
    /// The title page: a much larger headline (the app name).
    let hero: Bool?
}

// MARK: Layout

struct GridBackground: View {
    let size: CGSize

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [.brandNavy, .brandBlue],
                startPoint: .top,
                endPoint: .bottom
            )
            Canvas { context, canvasSize in
                let step = canvasSize.width / 18
                var path = Path()
                var x: CGFloat = 0
                while x <= canvasSize.width {
                    path.move(to: CGPoint(x: x, y: 0))
                    path.addLine(to: CGPoint(x: x, y: canvasSize.height))
                    x += step
                }
                var y: CGFloat = 0
                while y <= canvasSize.height {
                    path.move(to: CGPoint(x: 0, y: y))
                    path.addLine(to: CGPoint(x: canvasSize.width, y: y))
                    y += step
                }
                context.stroke(path, with: .color(.white.opacity(0.06)), lineWidth: max(1, step / 60))
            }
            // Soft light behind the device.
            RadialGradient(
                colors: [Color.brandPeriwinkle.opacity(0.35), .clear],
                center: UnitPoint(x: 0.5, y: 0.55),
                startRadius: 0,
                endRadius: size.width * 0.6
            )
        }
    }
}

struct Device: View {
    let image: NSImage
    let width: CGFloat
    let isTablet: Bool

    var body: some View {
        let aspect = image.size.height / image.size.width
        let bezel = width * (isTablet ? 0.022 : 0.028)
        // iPad screens have much tighter corners than iPhones.
        let screenRadius = width * (isTablet ? 0.03 : 0.11)
        Image(nsImage: image)
            .resizable()
            .interpolation(.high)
            .frame(width: width, height: width * aspect)
            .clipShape(RoundedRectangle(cornerRadius: screenRadius, style: .continuous))
            .padding(bezel)
            .background(
                RoundedRectangle(cornerRadius: screenRadius + bezel, style: .continuous)
                    .fill(Color.brandBezel)
            )
            .overlay(
                RoundedRectangle(cornerRadius: screenRadius + bezel, style: .continuous)
                    .strokeBorder(Color.brandPeriwinkle.opacity(0.35), lineWidth: bezel * 0.18)
            )
            .shadow(color: .black.opacity(0.45), radius: width * 0.06, y: width * 0.03)
    }
}

struct Pill: View {
    let text: String
    let highlighted: Bool
    let fontSize: CGFloat

    var body: some View {
        Text(text)
            .font(.system(size: fontSize, weight: .semibold, design: .rounded))
            .foregroundStyle(highlighted ? Color.brandNavy : Color.white)
            .padding(.horizontal, fontSize * 0.9)
            .padding(.vertical, fontSize * 0.45)
            .background(
                Capsule().fill(highlighted ? Color.brandPeriwinkle : Color.white.opacity(0.14))
            )
            .overlay(Capsule().strokeBorder(Color.white.opacity(highlighted ? 0 : 0.3), lineWidth: fontSize * 0.05))
    }
}

struct MarketingPage: View {
    let page: Page
    let screenshot: NSImage
    let size: CGSize

    var body: some View {
        let w = size.width
        // iPad canvases are wider for their height: shrink the device so it still fits.
        let isTablet = size.width / size.height > 0.6
        let deviceWidth = w * (isTablet ? 0.74 : 0.7)
        let headlineSize = w * (isTablet ? 0.065 : 0.105) * (page.hero == true ? 1.5 : 1)
        let pillSize = w * (isTablet ? 0.024 : 0.04)

        ZStack(alignment: .top) {
            GridBackground(size: size)

            VStack(spacing: w * 0.035) {
                VStack(spacing: w * 0.015) {
                    if let eyebrow = page.eyebrow {
                        Text(eyebrow)
                            .font(.system(size: headlineSize * 0.32, weight: .bold, design: .rounded))
                            .tracking(headlineSize * 0.12)
                            .foregroundStyle(Color.brandPeriwinkle)
                    }
                    Text(page.headline)
                        .font(.system(size: headlineSize, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white)
                        .multilineTextAlignment(.center)
                        .lineSpacing(-headlineSize * 0.1)
                        .minimumScaleFactor(0.6)
                }
                .padding(.top, size.height * 0.05)
                .padding(.horizontal, w * 0.06)

                FlowPills(pills: page.pills, fontSize: pillSize, spacing: pillSize * 0.5)
                    .frame(width: w * 0.9)

                Device(image: screenshot, width: deviceWidth, isTablet: isTablet)
                    .padding(.top, w * 0.02)
            }
        }
        .frame(width: size.width, height: size.height, alignment: .top)
        .clipped()
    }
}

/// Pills centred in rows that wrap to the available width.
struct FlowPills: View {
    let pills: [String]
    let fontSize: CGFloat
    let spacing: CGFloat

    var body: some View {
        FlowLayout(spacing: spacing) {
            ForEach(Array(pills.enumerated()), id: \.offset) { index, text in
                Pill(text: text, highlighted: index == 0, fontSize: fontSize)
            }
        }
    }
}

struct FlowLayout: Layout {
    let spacing: CGFloat

    private func rows(_ proposal: ProposedViewSize, _ subviews: Subviews) -> [[(Int, CGSize)]] {
        let maxWidth = proposal.width ?? .infinity
        var rows: [[(Int, CGSize)]] = [[]]
        var rowWidth: CGFloat = 0
        for (index, subview) in subviews.enumerated() {
            let size = subview.sizeThatFits(.unspecified)
            if !rows[rows.count - 1].isEmpty, rowWidth + spacing + size.width > maxWidth {
                rows.append([])
                rowWidth = 0
            }
            rowWidth += (rows[rows.count - 1].isEmpty ? 0 : spacing) + size.width
            rows[rows.count - 1].append((index, size))
        }
        return rows
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = rows(proposal, subviews)
        let height = rows.map { $0.map(\.1.height).max() ?? 0 }.reduce(0, +)
            + spacing * CGFloat(max(0, rows.count - 1))
        return CGSize(width: proposal.width ?? 0, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in rows(proposal, subviews) {
            let rowWidth = row.map(\.1.width).reduce(0, +) + spacing * CGFloat(row.count - 1)
            let rowHeight = row.map(\.1.height).max() ?? 0
            var x = bounds.midX - rowWidth / 2
            for (index, size) in row {
                subviews[index].place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
                x += size.width + spacing
            }
            y += rowHeight + spacing
        }
    }
}

// MARK: Main

let args = CommandLine.arguments
guard args.count == 4 else {
    FileHandle.standardError.write(Data("usage: Render.swift <screenshots dir> <output dir> <captions.json>\n".utf8))
    exit(2)
}
let inputRoot = URL(fileURLWithPath: args[1])
let outputRoot = URL(fileURLWithPath: args[2])
let config = try JSONSerialization.jsonObject(with: Data(contentsOf: URL(fileURLWithPath: args[3]))) as! [String: Any]
let fm = FileManager.default
var rendered = 0
var missing: [String] = []

MainActor.assumeIsolated {
    for (locale, value) in config where !locale.hasPrefix("_") {
        let pages = try! JSONDecoder().decode([Page].self, from: JSONSerialization.data(withJSONObject: value))
        let inputDir = inputRoot.appendingPathComponent(locale)
        let outputDir = outputRoot.appendingPathComponent(locale)
        try! fm.createDirectory(at: outputDir, withIntermediateDirectories: true)
        let captures = (try? fm.contentsOfDirectory(atPath: inputDir.path)) ?? []

        for (index, page) in pages.enumerated() {
            // Captures are named "<device>-<screenshot>.png", one per device.
            let matches = captures.filter { $0.hasSuffix("-\(page.screenshot).png") }
            if matches.isEmpty { missing.append("\(locale)/\(page.screenshot)") }
            for file in matches {
                guard let image = NSImage(contentsOf: inputDir.appendingPathComponent(file)),
                      let rep = image.representations.first else { continue }
                let pixelSize = CGSize(width: rep.pixelsWide, height: rep.pixelsHigh)
                let device = String(file.dropLast("-\(page.screenshot).png".count))

                let renderer = ImageRenderer(
                    content: MarketingPage(page: page, screenshot: image, size: pixelSize)
                )
                renderer.scale = 1
                guard let cgImage = renderer.cgImage else {
                    print("✗ failed to render \(file)")
                    continue
                }
                let png = NSBitmapImageRep(cgImage: cgImage).representation(using: .png, properties: [:])!
                let name = String(format: "%@-%02d_%@.png", device, index + 1, page.screenshot)
                try! png.write(to: outputDir.appendingPathComponent(name))
                print("✓ \(locale)/\(name) \(cgImage.width)x\(cgImage.height)")
                rendered += 1
            }
        }
    }
}

if !missing.isEmpty { print("Missing captures: \(missing.joined(separator: ", "))") }
print("Rendered \(rendered) images to \(outputRoot.path)")
exit(rendered > 0 ? 0 : 1)
