import SwiftUI
import ComposeApp

/// Native replacement for the Compose `WhatsNewHost`: presents the What's New sheet whenever
/// `WhatsNewService` has notes pending (the first launch of a release with published notes).
/// Dragging it down, or "Got it", dismisses it through the service.
struct WhatsNewHost: View {
    let service: WhatsNewService
    @StateObject private var pending: ObservedOptionalFlow<ReleaseNotes>

    init(service: WhatsNewService) {
        self.service = service
        _pending = StateObject(wrappedValue: ObservedOptionalFlow(service.pending))
    }

    var body: some View {
        Color.clear
            .sheet(item: Binding(
                get: { pending.value.map(WhatsNewPresentation.init) },
                set: { if $0 == nil, pending.current != nil { service.onDismissed() } }
            )) { presentation in
                WhatsNewSheet(notes: presentation.notes) { service.onDismissed() }
                    // Opens half-height for a long list; drag up to read on, down to dismiss.
                    .presentationDetents([.medium, .large])
                    .presentationDragIndicator(.visible)
            }
    }
}

private struct WhatsNewPresentation: Identifiable {
    let notes: ReleaseNotes
    var id: String { notes.version }
}

/// "What's new", the release's version, a scrollable list of its highlights, and a "Got it" button.
struct WhatsNewSheet: View {
    let notes: ReleaseNotes
    let onDone: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
                Text(ComposeStrings["whats_new_title"])
                    .font(.largeTitle.weight(.bold))
                Text(ReleaseNoteItemsKt.releaseVersionLabel(version: notes.version).localized)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .padding(.top, ChefTheme.Spacing.large)

            ScrollView {
                VStack(alignment: .leading, spacing: ChefTheme.Spacing.large) {
                    ForEach(Array(notes.items.enumerated()), id: \.offset) { _, item in
                        ReleaseNoteItemRow(item: item)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.vertical, ChefTheme.Spacing.large)
            }
            .scrollBounceBehavior(.basedOnSize)

            Button(action: onDone) {
                Text(ComposeStrings["whats_new_done"])
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .padding(.bottom, ChefTheme.Spacing.normal)
        }
        .padding(.horizontal, ChefTheme.Spacing.large)
        .tint(ChefTheme.primary)
    }
}

/// One highlight: a sparkle, a bold title, and the optional body beneath it.
struct ReleaseNoteItemRow: View {
    let item: ReleaseNoteItem

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: ChefTheme.Spacing.normal) {
            Image(systemName: "sparkles")
                .foregroundStyle(ChefTheme.primary)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
                Text(item.title)
                    .font(.headline)
                if let body = item.body {
                    Text(body)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }
}
