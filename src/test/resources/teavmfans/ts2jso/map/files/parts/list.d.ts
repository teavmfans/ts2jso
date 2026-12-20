import { Observable } from "other/observable";
import { Text } from "./text.js";
import { Options as TextOptions } from "./text";
export class YList<T> extends Observable {
    constructor(options?: Options);
    first(): T;
    text(options: TextOptions): Text;
    id: import("./ids.js").ID;
    place(): globalThis.Element;
}
type Options = { size: number };
export function make(n: import("./ids.js").ID): YList<string>;
export class Hidden { secret: string; }
