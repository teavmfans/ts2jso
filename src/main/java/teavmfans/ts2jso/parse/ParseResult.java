package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.TsDecl;

public record ParseResult(String file, List<TsDecl> decls, List<String> references, List<Diagnostic> diagnostics) {}
