package teavmfans.ts2jso.model;

import datapotter.datahelper.AsName;

/** How a Java method reaches JavaScript: by TeaVM itself, or through a Java body that calls the runtime helpers (GLUE). */
@AsName
public enum MethodKind { CALL, GET, SET, GLUE, CONSTRUCTOR, CALLBACK }
