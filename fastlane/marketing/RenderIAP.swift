// Renders the App Store promotional image for the ChefMate Premium in-app purchase: the app icon's
// chef hat and knife with an AI chat bubble, on the brand background used by Render.swift.
//
//   swift fastlane/marketing/RenderIAP.swift <app-icon.png> <output.png>
//
// App Store Connect wants a 1024x1024 image with no transparency, rounded corners or text: the
// store shows the purchase's display name and description beside it.

import AppKit
import SwiftUI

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
}

/// A four-pointed sparkle, the usual mark for AI features.
struct Sparkle: Shape {
    func path(in rect: CGRect) -> Path {
        let c = CGPoint(x: rect.midX, y: rect.midY)
        let rx = rect.width / 2, ry = rect.height / 2
        let pinch: CGFloat = 0.18
        var p = Path()
        p.move(to: CGPoint(x: c.x, y: c.y - ry))
        p.addQuadCurve(to: CGPoint(x: c.x + rx, y: c.y), control: CGPoint(x: c.x + rx * pinch, y: c.y - ry * pinch))
        p.addQuadCurve(to: CGPoint(x: c.x, y: c.y + ry), control: CGPoint(x: c.x + rx * pinch, y: c.y + ry * pinch))
        p.addQuadCurve(to: CGPoint(x: c.x - rx, y: c.y), control: CGPoint(x: c.x - rx * pinch, y: c.y + ry * pinch))
        p.addQuadCurve(to: CGPoint(x: c.x, y: c.y - ry), control: CGPoint(x: c.x - rx * pinch, y: c.y - ry * pinch))
        p.closeSubpath()
        return p
    }
}

/// A rounded chat bubble with its tail at the bottom left.
struct ChatBubble: Shape {
    func path(in rect: CGRect) -> Path {
        let body = CGRect(x: rect.minX, y: rect.minY, width: rect.width, height: rect.height * 0.8)
        var p = Path(roundedRect: body, cornerRadius: body.height * 0.32, style: .continuous)
        var tail = Path()
        tail.move(to: CGPoint(x: body.minX + body.width * 0.16, y: body.maxY - 2))
        tail.addLine(to: CGPoint(x: body.minX + body.width * 0.08, y: rect.maxY))
        tail.addLine(to: CGPoint(x: body.minX + body.width * 0.38, y: body.maxY - 2))
        tail.closeSubpath()
        p.addPath(tail)
        return p
    }
}

struct Background: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: [.brandNavy, .brandBlue], startPoint: .top, endPoint: .bottom)
            Canvas { context, size in
                let step = size.width / 12
                var path = Path()
                var x: CGFloat = 0
                while x <= size.width {
                    path.move(to: CGPoint(x: x, y: 0))
                    path.addLine(to: CGPoint(x: x, y: size.height))
                    x += step
                }
                var y: CGFloat = 0
                while y <= size.height {
                    path.move(to: CGPoint(x: 0, y: y))
                    path.addLine(to: CGPoint(x: size.width, y: y))
                    y += step
                }
                context.stroke(path, with: .color(.white.opacity(0.06)), lineWidth: 1.5)
            }
            RadialGradient(
                colors: [Color.brandPeriwinkle.opacity(0.45), .clear],
                center: UnitPoint(x: 0.45, y: 0.58),
                startRadius: 0,
                endRadius: 560
            )
        }
    }
}

struct PromoImage: View {
    let iconArt: NSImage
    let side: CGFloat = 1024

    var body: some View {
        ZStack {
            Background()

            // The chef hat and knife, faded into the background at the edges.
            Image(nsImage: iconArt)
                .resizable()
                .interpolation(.high)
                .frame(width: 760, height: 760)
                .mask(
                    RadialGradient(colors: [.black, .black, .clear], center: .center, startRadius: 0, endRadius: 450)
                )
                .offset(x: -70, y: 90)

            // AI chat bubble.
            ZStack {
                ChatBubble()
                    .fill(
                        LinearGradient(
                            colors: [.white, Color.brandPeriwinkle],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .shadow(color: .black.opacity(0.35), radius: 30, y: 14)
                HStack(alignment: .center, spacing: 18) {
                    Sparkle().fill(Color.brandBlue).frame(width: 110, height: 110)
                    VStack(spacing: 22) {
                        Sparkle().fill(Color.brandBlue.opacity(0.75)).frame(width: 52, height: 52)
                        Sparkle().fill(Color.brandBlue.opacity(0.55)).frame(width: 34, height: 34)
                    }
                }
                .offset(y: -22)
            }
            .frame(width: 330, height: 270)
            .rotationEffect(.degrees(-4))
            .offset(x: 250, y: -270)

            // Stray sparkles.
            Sparkle().fill(.white.opacity(0.9)).frame(width: 46, height: 46).offset(x: -360, y: -330)
            Sparkle().fill(Color.brandPeriwinkle.opacity(0.8)).frame(width: 28, height: 28).offset(x: -270, y: -400)
            Sparkle().fill(.white.opacity(0.85)).frame(width: 36, height: 36).offset(x: 400, y: 40)
            Sparkle().fill(Color.brandPeriwinkle.opacity(0.7)).frame(width: 22, height: 22).offset(x: 60, y: -420)
        }
        .frame(width: side, height: side)
        .clipped()
    }
}

let args = CommandLine.arguments
guard args.count == 3, let icon = NSImage(contentsOfFile: args[1]),
      let cg = icon.cgImage(forProposedRect: nil, context: nil, hints: nil)
else {
    FileHandle.standardError.write("usage: swift RenderIAP.swift <app-icon.png> <output.png>\n".data(using: .utf8)!)
    exit(1)
}

// The icon's artwork sits in its middle; crop away the flat border (and the corner mark).
let cropSide = Double(cg.width) * 0.68
let crop = CGRect(
    x: (Double(cg.width) - cropSide) / 2 - Double(cg.width) * 0.02,
    y: (Double(cg.height) - cropSide) / 2 + Double(cg.height) * 0.03,
    width: cropSide,
    height: cropSide
)
let art = NSImage(cgImage: cg.cropping(to: crop)!, size: NSSize(width: cropSide, height: cropSide))

MainActor.assumeIsolated {
    let renderer = ImageRenderer(content: PromoImage(iconArt: art))
    renderer.scale = 1
    guard let image = renderer.cgImage else { fatalError("render failed") }
    // Flatten onto an opaque context: App Store Connect rejects images with an alpha channel.
    let ctx = CGContext(
        data: nil, width: image.width, height: image.height, bitsPerComponent: 8, bytesPerRow: 0,
        space: CGColorSpace(name: CGColorSpace.sRGB)!,
        bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
    )!
    ctx.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
    let rep = NSBitmapImageRep(cgImage: ctx.makeImage()!)
    try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: args[2]))
    print("Wrote \(args[2]) (\(image.width)x\(image.height))")
}
