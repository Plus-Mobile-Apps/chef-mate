import SQLite3

// The macOS SDK's libsqlite3 leaves out extension loading, but the Kotlin SQLite driver's bindings
// reference these two symbols, so the app won't link without them. ChefMate loads no extensions;
// anything that tried would get a plain SQLite error.

@_cdecl("sqlite3_enable_load_extension")
public func sqlite3EnableLoadExtensionStub(_ db: OpaquePointer?, _ onoff: Int32) -> Int32 {
    SQLITE_ERROR
}

@_cdecl("sqlite3_load_extension")
public func sqlite3LoadExtensionStub(
    _ db: OpaquePointer?,
    _ file: UnsafePointer<CChar>?,
    _ entryPoint: UnsafePointer<CChar>?,
    _ errorMessage: UnsafeMutablePointer<UnsafeMutablePointer<CChar>?>?
) -> Int32 {
    SQLITE_ERROR
}
