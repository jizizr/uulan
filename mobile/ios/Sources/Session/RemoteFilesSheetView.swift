import SwiftUI
import UulanAppleCore

private enum RemoteFileSortKey: String, CaseIterable {
    case name
    case modified
    case size

    var label: String {
        switch self {
        case .name: return UulanL10n.tr("名称", "Name")
        case .modified: return UulanL10n.tr("修改日期", "Modified")
        case .size: return UulanL10n.tr("大小", "Size")
        }
    }
}

struct RemoteFilesSheetView: View {
    @ObservedObject var viewModel: SessionViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var currentDir: String = ""
    @State private var pathInput: String = UulanL10n.tr("对方电脑", "Remote PC")
    @State private var parentDir: String?
    @State private var entries: [RemoteFileEntry] = []
    @State private var selectedPaths: Set<String> = []
    @State private var loading = false
    @State private var errorMessage: String?
    @State private var listedOnce = false
    @State private var requestSeq = 0
    @State private var sortKey: RemoteFileSortKey = .name
    @State private var sortAscending = true
    @State private var showHidden = false

    private static var topDisplayName: String { UulanL10n.tr("对方电脑", "Remote PC") }
    private static let dateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy/MM/dd HH:mm"
        return f
    }()

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                addressBar
                Divider()
                fileList
                Divider()
                bottomBar
            }
            .navigationTitle(UulanL10n.tr("从「\(viewModel.info.hostName)」下载", "Download from \"\(viewModel.info.hostName)\""))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(UulanL10n.tr("关闭", "Close")) { dismiss() }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Toggle(UulanL10n.tr("显示隐藏文件", "Show hidden files"), isOn: Binding(
                            get: { showHidden },
                            set: { next in
                                showHidden = next
                                loadDirectory(currentDir)
                            }
                        ))
                        Divider()
                        ForEach(RemoteFileSortKey.allCases, id: \.self) { key in
                            Button {
                                if sortKey == key {
                                    sortAscending.toggle()
                                } else {
                                    sortKey = key
                                    sortAscending = key == .name
                                }
                                entries = sortedEntries(entries, dir: currentDir)
                            } label: {
                                if sortKey == key {
                                    Label(
                                        "\(key.label) (\(sortAscending ? UulanL10n.tr("升序", "Asc") : UulanL10n.tr("降序", "Desc")))",
                                        systemImage: "checkmark"
                                    )
                                } else {
                                    Text(key.label)
                                }
                            }
                        }
                    } label: {
                        Image(systemName: "arrow.up.arrow.down")
                    }
                }
            }
        }
        .onAppear {
            loadDirectory(viewModel.browsePath)
        }
        .onDisappear {
            viewModel.browsePath = currentDir
        }
    }

    private var addressBar: some View {
        HStack(spacing: 8) {
            Button {
                if let p = parentDir {
                    loadDirectory(p)
                }
            } label: {
                Image(systemName: "chevron.up")
                    .frame(width: 30, height: 30)
            }
            .buttonStyle(.bordered)
            .disabled(loading || parentDir == nil)

            Button {
                loadDirectory(currentDir)
            } label: {
                Image(systemName: "arrow.clockwise")
                    .frame(width: 30, height: 30)
            }
            .buttonStyle(.bordered)
            .disabled(loading)

            TextField(Self.topDisplayName, text: $pathInput)
                .textFieldStyle(.roundedBorder)
                .font(.footnote.monospaced())
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .submitLabel(.go)
                .onSubmit {
                    let trimmed = pathInput.trimmingCharacters(in: .whitespacesAndNewlines)
                        .trimmingCharacters(in: CharacterSet(charactersIn: "\""))
                    loadDirectory(trimmed == Self.topDisplayName || trimmed == "对方电脑" || trimmed == "Remote PC" ? "" : trimmed)
                }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
    }

    @ViewBuilder
    private var fileList: some View {
        if loading && entries.isEmpty {
            VStack(spacing: 12) {
                ProgressView()
                Text(UulanL10n.tr("正在读取…", "Loading…"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if entries.isEmpty {
            VStack(spacing: 8) {
                Image(systemName: "folder")
                    .font(.largeTitle)
                    .foregroundStyle(.secondary)
                Text(errorMessage ?? UulanL10n.tr("此文件夹为空", "Empty folder"))
                    .font(.subheadline)
                    .foregroundStyle(errorMessage == nil ? Color.secondary : Color.red)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding()
        } else {
            List {
                ForEach(entries) { entry in
                    row(for: entry)
                }
            }
            .listStyle(.plain)
            .refreshable {
                loadDirectory(currentDir)
            }
        }
    }

    private func row(for entry: RemoteFileEntry) -> some View {
        let isSelected = selectedPaths.contains(entry.path)
        return HStack(spacing: 12) {
            Button {
                if entry.kind != "drive" {
                    toggleSelection(entry)
                }
            } label: {
                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                    .foregroundStyle(entry.kind == "drive" ? Color(.quaternaryLabel) : (isSelected ? Color.accentColor : Color.secondary))
                    .font(.title3)
            }
            .buttonStyle(.plain)
            .disabled(entry.kind == "drive")

            Image(systemName: iconName(for: entry))
                .foregroundStyle(iconColor(for: entry))
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 2) {
                Text(entry.name)
                    .lineLimit(1)
                    .truncationMode(.middle)
                HStack(spacing: 10) {
                    if let mod = entry.modified {
                        Text(Self.dateFormatter.string(from: mod))
                    }
                    if entry.kind == "file" {
                        Text(ByteCountFormatter.string(fromByteCount: Int64(entry.size), countStyle: .file))
                    }
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }

            Spacer()

            if entry.isFolder {
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture {
            if entry.isFolder {
                loadDirectory(entry.path)
            } else {
                toggleSelection(entry)
            }
        }
    }

    private var bottomBar: some View {
        HStack(spacing: 12) {
            if loading {
                ProgressView()
                    .scaleEffect(0.85)
            }
            Text(statusText)
                .font(.caption)
                .foregroundStyle(errorMessage != nil ? .red : .secondary)
                .lineLimit(2)

            Spacer()

            Button(UulanL10n.tr("下载到本机", "Download")) {
                downloadSelected()
            }
            .buttonStyle(.borderedProminent)
            .disabled(!canDownload)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
    }

    private var pickedEntries: [RemoteFileEntry] {
        entries.filter { selectedPaths.contains($0.path) && $0.kind != "drive" }
    }

    private var canDownload: Bool {
        !loading && !pickedEntries.isEmpty
    }

    private var statusText: String {
        if loading { return UulanL10n.tr("正在读取…", "Loading…") }
        if let errorMessage { return errorMessage }
        let picked = pickedEntries
        if picked.isEmpty {
            return UulanL10n.tr("\(entries.count) 项", "\(entries.count) items")
        }
        if picked.allSatisfy({ !$0.isFolder }) {
            let bytes = picked.reduce(UInt64(0)) { $0 + $1.size }
            let sizeStr = ByteCountFormatter.string(fromByteCount: Int64(bytes), countStyle: .file)
            return UulanL10n.tr(
                "\(entries.count) 项，已选 \(picked.count) 项（\(sizeStr)）",
                "\(entries.count) items, \(picked.count) selected (\(sizeStr))"
            )
        }
        return UulanL10n.tr(
            "\(entries.count) 项，已选 \(picked.count) 项",
            "\(entries.count) items, \(picked.count) selected"
        )
    }

    private func toggleSelection(_ entry: RemoteFileEntry) {
        if selectedPaths.contains(entry.path) {
            selectedPaths.remove(entry.path)
        } else {
            selectedPaths.insert(entry.path)
        }
    }

    private func iconName(for entry: RemoteFileEntry) -> String {
        switch entry.kind {
        case "drive": return "internaldrive"
        case "place": return "folder.badge.person.crop"
        case "folder": return "folder.fill"
        default: return "doc"
        }
    }

    private func iconColor(for entry: RemoteFileEntry) -> Color {
        switch entry.kind {
        case "drive": return .gray
        case "place", "folder": return .blue
        default: return .secondary
        }
    }

    private func sortedEntries(_ list: [RemoteFileEntry], dir: String) -> [RemoteFileEntry] {
        guard !dir.isEmpty else { return list }
        return list.sorted { a, b in
            if a.isFolder != b.isFolder { return a.isFolder }
            let o: ComparisonResult
            switch sortKey {
            case .modified:
                o = (a.modified ?? .distantPast).compare(b.modified ?? .distantPast)
            case .size:
                o = a.size == b.size ? .orderedSame : (a.size < b.size ? .orderedAscending : .orderedDescending)
            case .name:
                o = .orderedSame
            }
            let r = o != .orderedSame ? o : a.name.localizedStandardCompare(b.name)
            return sortAscending ? (r == .orderedAscending) : (r == .orderedDescending)
        }
    }

    private func loadDirectory(_ path: String) {
        requestSeq += 1
        let seq = requestSeq
        loading = true
        errorMessage = nil
        let vid = viewModel.viewerId

        DispatchQueue.global(qos: .userInitiated).async {
            let listing = MobileBridge.listDirectory(viewerId: vid, path: path, hidden: showHidden)
            DispatchQueue.main.async {
                guard seq == requestSeq else { return }
                loading = false
                if let listing, listing.error == nil {
                    currentDir = listing.dir
                    parentDir = listing.parent
                    pathInput = listing.dir.isEmpty ? Self.topDisplayName : listing.dir
                    selectedPaths.removeAll()
                    entries = sortedEntries(listing.entries, dir: listing.dir)
                    listedOnce = true
                } else if !listedOnce && !path.isEmpty {
                    loadDirectory("")
                } else {
                    errorMessage = listing?.error ?? UulanL10n.tr("对方电脑没有回应", "Remote did not respond")
                }
            }
        }
    }

    private func downloadSelected() {
        let picked = pickedEntries
        guard let first = picked.first else { return }
        let ok = MobileBridge.downloadFiles(viewerId: viewModel.viewerId, paths: picked.map(\.path))
        guard ok else {
            errorMessage = UulanL10n.tr("文件传输连接已断开，请关闭后再试", "File transfer disconnected. Close and try again.")
            return
        }
        let label = picked.count == 1
            ? UulanL10n.tr("「\(first.name)」", "\"\(first.name)\"")
            : UulanL10n.tr("「\(first.name)」等 \(picked.count) 项", "\"\(first.name)\" and \(picked.count - 1) more")
        viewModel.showToast(UulanL10n.tr("正在请对方发送\(label)…", "Requesting \(label) from remote…"))
        dismiss()
    }
}
