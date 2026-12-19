package teavmfans.ts2jso.ast;

import module java.base;

public sealed interface TsDecl permits DInterface, DClass, DTypeAlias, DFunction, DVar, DEnum, DNamespace, DModule, DGlobal,
        DImport, DImportEquals, DExport, DExportStar, DExportAssign, DExportAsNamespace {
    String doc();
    Set<teavmfans.ts2jso.ast.Modifier> mods();
    int line();
    String name();
}
