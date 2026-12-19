package teavmfans.ts2jso.ast;

public sealed interface TsType permits TKeyword, TLiteral, TTemplate, TRef, TQuery, TImportType, TUnion, TIntersection,
        TArray, TTuple, TObject, TMapped, TFunction, TConditional, TInfer, TOperator, TIndexed, TPredicate {}
