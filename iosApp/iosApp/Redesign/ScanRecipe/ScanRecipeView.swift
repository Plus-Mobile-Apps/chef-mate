import SwiftUI
import PhotosUI
#if canImport(UIKit)
import UIKit
#endif
import ComposeApp

/// The redesigned "Scan from photo" screen, mirroring the Compose `ScanRecipeScreen`: photos taken
/// with the camera or picked from the library collect in a carousel under a large preview, one can
/// be cropped into the recipe photo, and "Create recipe" sends them all to the extractor. Every
/// decision (photo cap, cover tracking, extraction, the discard prompt) stays in `ScanRecipeBloc`.
///
/// Back goes through the BLoC so leaving with photos asks before discarding them; the edge swipe
/// is disabled while there are photos to lose.
struct ScanRecipeView: View {
    let bloc: ScanRecipeBloc
    @StateObject private var model: ObservedFlow<ScanRecipeBlocModel>

    @State private var pickerItems: [PhotosPickerItem] = []
    @State private var isPickerPresented = false
    @State private var isCameraPresented = false
    @State private var isImporting = false
    @State private var cropTarget: CropTarget?
    @State private var images = ScanImageCache()

    init(bloc: ScanRecipeBloc) {
        self.bloc = bloc
        _model = StateObject(wrappedValue: ObservedFlow(bloc.state))
    }

    private var hasCamera: Bool {
        #if os(iOS)
        UIImagePickerController.isSourceTypeAvailable(.camera)
        #else
        false
        #endif
    }

    var body: some View {
        let state = model.value
        Group {
            if state.photos.isEmpty {
                emptyState(state)
            } else {
                content(state)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .overlay { if state.isExtracting { ExtractingOverlay() } }
        .navigationTitle(ComposeStrings["scan_recipe_title"])
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(true)
        .blocksSwipeBack(!state.photos.isEmpty)
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button(action: bloc.onBackClicked) {
                    Label(ComposeStrings["edit_recipe_back"], systemImage: "chevron.backward")
                }
                .disabled(state.isExtracting)
            }
        }
        .tint(ChefTheme.primary)
        .photosPicker(
            isPresented: $isPickerPresented,
            selection: $pickerItems,
            maxSelectionCount: max(1, Int(state.remainingPhotoSlots)),
            selectionBehavior: .ordered,
            matching: .images,
            preferredItemEncoding: .compatible
        )
        .onChange(of: pickerItems) {
            let items = pickerItems
            guard !items.isEmpty else { return }
            pickerItems = []
            Task { await importPicked(items) }
        }
        .fullScreenCover(isPresented: $isCameraPresented) {
            CameraCaptureView { image in
                isCameraPresented = false
                guard let image else { return }
                addPhotos([image])
            }
            .ignoresSafeArea()
        }
        .fullScreenCover(item: $cropTarget) { target in
            PhotoCropView(image: target.image, onCancel: { cropTarget = nil }) { data in
                bloc.onCoverPhotoCropped(photoId: target.photoId, croppedBytes: NativeBytes.shared.fromData(data: data))
                cropTarget = nil
            }
        }
        .alert(ComposeStrings["scan_recipe_failed_title"], isPresented: errorBinding) {
            Button("OK", action: bloc.onErrorDismissed)
        } message: {
            Text(state.error?.localized ?? "")
        }
        .alert(ComposeStrings["scan_recipe_discard_title"], isPresented: discardBinding) {
            Button(ComposeStrings["scan_recipe_discard_confirm"], role: .destructive, action: bloc.onDiscardConfirmed)
            Button(ComposeStrings["scan_recipe_discard_cancel"], role: .cancel, action: bloc.onDiscardCancelled)
        } message: {
            Text(ComposeStrings["scan_recipe_discard_message"])
        }
        .onChange(of: state.photos.map(\.id)) { images.retain(ids: Set(state.photos.map(\.id))) }
    }

    // MARK: - Empty state

    private func emptyState(_ state: ScanRecipeBlocModel) -> some View {
        VStack(spacing: ChefTheme.Spacing.normal) {
            Spacer()
            Image(systemName: "doc.text.viewfinder")
                .font(.system(size: 64))
                .foregroundStyle(ChefTheme.primary)
            Text(ComposeStrings["scan_recipe_empty_title"])
                .font(.title2.weight(.semibold))
                .multilineTextAlignment(.center)
            Text(ComposeStrings["scan_recipe_empty_body"])
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Spacer()
            VStack(spacing: ChefTheme.Spacing.small) {
                if hasCamera {
                    Button { isCameraPresented = true } label: {
                        Label(ComposeStrings["scan_recipe_take_photo"], systemImage: "camera")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                }
                let choose = Button { isPickerPresented = true } label: {
                    Label(ComposeStrings["scan_recipe_choose_photos"], systemImage: "photo.on.rectangle")
                        .frame(maxWidth: .infinity)
                }
                // Without a camera, choosing photos is the main action.
                if hasCamera {
                    choose.buttonStyle(.bordered)
                } else {
                    choose.buttonStyle(.borderedProminent)
                }
            }
            .controlSize(.large)
            .disabled(isImporting)
        }
        .padding(ChefTheme.Spacing.large)
        .overlay { if isImporting { ProgressView() } }
    }

    // MARK: - Photos

    private func content(_ state: ScanRecipeBlocModel) -> some View {
        VStack(spacing: ChefTheme.Spacing.normal) {
            if let selected = state.selectedPhoto {
                preview(selected, state: state)
                coverRow(selected, state: state)
            }
            carousel(state)
        }
        .padding(.top, ChefTheme.Spacing.normal)
        .safeAreaInset(edge: .bottom) {
            Button(action: bloc.onExtractClicked) {
                Label(ComposeStrings["scan_recipe_extract"], systemImage: "sparkles")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .disabled(!state.canExtract)
            .padding(.horizontal, ChefTheme.Spacing.normal)
            .padding(.vertical, ChefTheme.Spacing.small)
            .background(.bar)
        }
    }

    private func preview(_ photo: ScanRecipeBlocScanPhoto, state: ScanRecipeBlocModel) -> some View {
        Group {
            if let image = images.image(for: photo) {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFit()
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    // The badge sits on the photo itself, not the space around it.
                    .overlay(alignment: .topLeading) {
                        if state.coverPhoto?.sourcePhotoId == photo.id {
                            Label(ComposeStrings["scan_recipe_cover_badge"], systemImage: "star.fill")
                                .font(.caption.weight(.semibold))
                                .padding(.horizontal, ChefTheme.Spacing.small)
                                .padding(.vertical, ChefTheme.Spacing.extraSmall)
                                .background(.ultraThinMaterial, in: Capsule())
                                .padding(ChefTheme.Spacing.small)
                        }
                    }
                    .accessibilityLabel(pageLabel(photo, state: state))
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, ChefTheme.Spacing.normal)
    }

    private func coverRow(_ photo: ScanRecipeBlocScanPhoto, state: ScanRecipeBlocModel) -> some View {
        let isCover = state.coverPhoto?.sourcePhotoId == photo.id
        return HStack(spacing: ChefTheme.Spacing.small) {
            Button {
                if let image = images.image(for: photo) {
                    cropTarget = CropTarget(photoId: photo.id, image: image)
                }
            } label: {
                Label(
                    ComposeStrings[isCover ? "scan_recipe_recrop_cover" : "scan_recipe_set_cover"],
                    systemImage: "crop"
                )
            }
            .buttonStyle(.bordered)
            if state.coverPhoto != nil {
                Button(role: .destructive, action: bloc.onClearCoverPhotoClicked) {
                    Image(systemName: "trash")
                }
                .buttonStyle(.bordered)
                .accessibilityLabel(ComposeStrings["scan_recipe_clear_cover"])
            }
        }
        .disabled(state.isExtracting)
    }

    private func carousel(_ state: ScanRecipeBlocModel) -> some View {
        VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
            Text(ComposeStrings["scan_recipe_photo_count", [
                "count": "\(state.photos.count)",
                "max": "\(state.maxPhotos)",
            ]])
            .font(.footnote)
            .foregroundStyle(.secondary)
            .padding(.horizontal, ChefTheme.Spacing.normal)

            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: ChefTheme.Spacing.small) {
                        ForEach(Array(state.photos.enumerated()), id: \.element.id) { index, photo in
                            thumbnail(photo, number: index + 1, state: state)
                                .id(photo.id)
                        }
                        if state.canAddPhotos {
                            if hasCamera {
                                AddTile(title: ComposeStrings["scan_recipe_take_photo"], systemImage: "camera") {
                                    isCameraPresented = true
                                }
                            }
                            AddTile(title: ComposeStrings["scan_recipe_add_photo"], systemImage: "plus") {
                                isPickerPresented = true
                            }
                            .overlay { if isImporting { ProgressView() } }
                            .disabled(isImporting)
                        }
                    }
                    .padding(.horizontal, ChefTheme.Spacing.normal)
                    .padding(.top, ChefTheme.Spacing.small)
                }
                .onChange(of: state.photos.last?.id) {
                    guard let newest = state.photos.last?.id else { return }
                    withAnimation { proxy.scrollTo(newest, anchor: .trailing) }
                }
            }
        }
        .padding(.bottom, ChefTheme.Spacing.small)
    }

    private func thumbnail(_ photo: ScanRecipeBlocScanPhoto, number: Int, state: ScanRecipeBlocModel) -> some View {
        let isSelected = state.selectedPhoto?.id == photo.id
        let isCover = state.coverPhoto?.sourcePhotoId == photo.id
        return Button { bloc.onPhotoSelected(photoId: photo.id) } label: {
            ZStack(alignment: .bottomLeading) {
                Group {
                    if let image = images.thumbnail(for: photo) {
                        Image(uiImage: image).resizable().scaledToFill()
                    } else {
                        Color.secondary.opacity(0.2)
                    }
                }
                .frame(width: Self.thumbnailSize.width, height: Self.thumbnailSize.height)
                .clipped()

                HStack(spacing: 2) {
                    if isCover { Image(systemName: "star.fill") }
                    Text("\(number)")
                }
                .font(.caption2.weight(.bold))
                .foregroundStyle(.white)
                .padding(.horizontal, 5)
                .padding(.vertical, 2)
                .background(Color.black.opacity(0.55), in: Capsule())
                .padding(4)
            }
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .overlay(
                RoundedRectangle(cornerRadius: 8)
                    .stroke(isSelected ? ChefTheme.primary : .clear, lineWidth: 3)
            )
        }
        .buttonStyle(.plain)
        .accessibilityLabel(pageLabel(photo, state: state))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .overlay(alignment: .topTrailing) {
            Button { bloc.onRemovePhotoClicked(photoId: photo.id) } label: {
                Image(systemName: "xmark")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(.white)
                    .frame(width: 22, height: 22)
                    .background(Color.black.opacity(0.55), in: Circle())
            }
            .buttonStyle(.plain)
            .padding(4)
            .accessibilityLabel(ComposeStrings["scan_recipe_remove_photo", ["number": "\(number)"]])
            .disabled(state.isExtracting)
        }
    }

    private static let thumbnailSize = CGSize(width: 72, height: 96)

    private func pageLabel(_ photo: ScanRecipeBlocScanPhoto, state: ScanRecipeBlocModel) -> String {
        let index = state.photos.firstIndex { $0.id == photo.id } ?? 0
        return ComposeStrings["scan_recipe_page", ["number": "\(index + 1)"]]
    }

    // MARK: - Adding photos

    private func importPicked(_ items: [PhotosPickerItem]) async {
        isImporting = true
        defer { isImporting = false }
        var picked: [UIImage] = []
        for item in items {
            if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                picked.append(image)
            }
        }
        addPhotos(picked)
    }

    /// Hands photos to the BLoC as upright JPEGs capped at 2048px, the same as the Compose pickers
    /// (`SCAN_IMAGE_MAX_DIMENSION`), so the extraction request stays a sane size.
    private func addPhotos(_ photos: [UIImage]) {
        let picked = photos.compactMap { image -> PublicPickedImage? in
            guard let data = image.uprightJpeg(maxDimension: 2048) else { return nil }
            return PublicPickedImage(bytes: NativeBytes.shared.fromData(data: data), fileExtension: "jpg")
        }
        guard !picked.isEmpty else { return }
        bloc.onPhotosAdded(photos: picked)
    }

    // MARK: - Bindings

    private var errorBinding: Binding<Bool> {
        Binding(get: { model.value.error != nil }, set: { if !$0 { bloc.onErrorDismissed() } })
    }

    private var discardBinding: Binding<Bool> {
        Binding(get: { model.value.showDiscardDialog }, set: { if !$0 { bloc.onDiscardCancelled() } })
    }
}

/// A photo the user is cropping into the recipe photo.
private struct CropTarget: Identifiable {
    let id = UUID()
    let photoId: Int64
    let image: UIImage
}

/// A dashed tile at the end of the carousel that adds another photo.
private struct AddTile: View {
    let title: String
    let systemImage: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: ChefTheme.Spacing.extraSmall) {
                Image(systemName: systemImage).font(.title3)
                Text(title)
                    .font(.caption2)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
            }
            .foregroundStyle(ChefTheme.primary)
            .frame(width: 72, height: 96)
            .background(
                RoundedRectangle(cornerRadius: 8)
                    .strokeBorder(ChefTheme.primary, style: StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            )
        }
        .buttonStyle(.plain)
    }
}

/// Blocks the screen while the photos are being read into a recipe.
private struct ExtractingOverlay: View {
    var body: some View {
        ZStack {
            Color.black.opacity(0.3).ignoresSafeArea()
            VStack(spacing: ChefTheme.Spacing.normal) {
                ProgressView().controlSize(.large)
                Text(ComposeStrings["scan_recipe_extracting_title"])
                    .font(.headline)
                Text(ComposeStrings["scan_recipe_extracting_message"])
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }
            .padding(ChefTheme.Spacing.large)
            .frame(maxWidth: 300)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16))
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.updatesFrequently)
    }
}

/// Decodes each scanned photo's JPEG once, keeping a full-size image for the preview and crop and a
/// small one for its carousel thumbnail.
private final class ScanImageCache {
    private var full: [Int64: UIImage] = [:]
    private var thumbnails: [Int64: UIImage] = [:]

    func image(for photo: ScanRecipeBlocScanPhoto) -> UIImage? {
        if let cached = full[photo.id] { return cached }
        let image = UIImage(data: NativeBytes.shared.toData(bytes: photo.bytes))
        full[photo.id] = image
        return image
    }

    func thumbnail(for photo: ScanRecipeBlocScanPhoto) -> UIImage? {
        if let cached = thumbnails[photo.id] { return cached }
        let thumbnail = image(for: photo)?.preparingThumbnail(of: CGSize(width: 144, height: 192))
        thumbnails[photo.id] = thumbnail
        return thumbnail
    }

    /// Forgets photos that were removed.
    func retain(ids: Set<Int64>) {
        full = full.filter { ids.contains($0.key) }
        thumbnails = thumbnails.filter { ids.contains($0.key) }
    }
}

#if os(iOS)
/// The system camera, returning the captured photo (or nil when cancelled).
private struct CameraCaptureView: UIViewControllerRepresentable {
    let onFinish: (UIImage?) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onFinish: onFinish) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onFinish: (UIImage?) -> Void

        init(onFinish: @escaping (UIImage?) -> Void) { self.onFinish = onFinish }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            onFinish(info[.originalImage] as? UIImage)
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { onFinish(nil) }
    }
}
#else
/// Macs scan from picked photos only: `hasCamera` is false, so this is never presented.
private struct CameraCaptureView: View {
    let onFinish: (UIImage?) -> Void

    var body: some View { EmptyView() }
}
#endif

private extension UIImage {
    /// This image drawn upright at 1x, its longest side at most `maxDimension`, as JPEG.
    func uprightJpeg(maxDimension: CGFloat) -> Data? {
        let longest = max(size.width, size.height)
        guard longest > 0 else { return nil }
        let ratio = min(1, maxDimension / longest)
        let target = CGSize(width: (size.width * ratio).rounded(), height: (size.height * ratio).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: target, format: format).jpegData(withCompressionQuality: 0.85) { _ in
            draw(in: CGRect(origin: .zero, size: target))
        }
    }
}
