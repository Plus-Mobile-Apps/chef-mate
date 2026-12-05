import SwiftUI
import ComposeApp

/// The redesigned Settings → What's new screen, mirroring the Android `ReleaseNotesScreen`: every
/// published release's notes, newest first, one section per version. The next page loads as the
/// last section scrolls into view; a failed page shows a retry row in place of the spinner.
struct ReleaseNotesView: View {
    let bloc: ReleaseNotesBloc
    @StateObject private var model: ObservedFlow<ReleaseNotesBlocModel>

    init(bloc: ReleaseNotesBloc) {
        self.bloc = bloc
        _model = StateObject(wrappedValue: ObservedFlow(bloc.state))
    }

    var body: some View {
        content(model.value)
            .navigationTitle(ComposeStrings["whats_new_title"])
            .tint(ChefTheme.primary)
    }

    @ViewBuilder
    private func content(_ state: ReleaseNotesBlocModel) -> some View {
        if !state.releases.isEmpty {
            List {
                ForEach(state.releases, id: \.version) { release in
                    Section {
                        ForEach(Array(release.items.enumerated()), id: \.offset) { _, item in
                            ReleaseNoteItemRow(item: item)
                                .padding(.vertical, ChefTheme.Spacing.extraSmall)
                        }
                    } header: {
                        Text(ReleaseNoteItemsKt.releaseVersionLabel(version: release.version).localized)
                    }
                    .onAppear {
                        if release === state.releases.last { bloc.onLoadMore() }
                    }
                }
                footer(state.status)
            }
            .listStyle(.insetGrouped)
        } else if state.status == .loading {
            ProgressView()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if state.status == .error {
            errorBlock
        } else {
            StatusBlock(
                systemImage: "sparkles",
                title: ComposeStrings["release_notes_empty_title"],
                message: ComposeStrings["release_notes_empty_message"]
            )
        }
    }

    @ViewBuilder
    private func footer(_ status: ReleaseNotesBlocStatus) -> some View {
        if status == .loading {
            ProgressView()
                .frame(maxWidth: .infinity)
                .listRowBackground(Color.clear)
        } else if status == .error {
            VStack(spacing: ChefTheme.Spacing.small) {
                Text(ComposeStrings["release_notes_error"])
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                Button(ComposeStrings["release_notes_retry"], action: bloc.onRetry)
                    .buttonStyle(.bordered)
            }
            .frame(maxWidth: .infinity)
            .listRowBackground(Color.clear)
        }
    }

    private var errorBlock: some View {
        StatusBlock(
            systemImage: "exclamationmark.triangle",
            message: ComposeStrings["release_notes_error"],
            isError: true
        ) {
            Button(ComposeStrings["release_notes_retry"], action: bloc.onRetry)
                .buttonStyle(.bordered)
        }
    }
}
