package teavmfans.ts2jso.ast;

public sealed interface TsDecl permits DInterface, DClass, DTypeAlias, DFunction, DVar, DEnum, DNamespace, DModule, DGlobal,
        DImport, DImportEquals, DExport, DExportStar, DExportAssign, DExportAsNamespace {}
