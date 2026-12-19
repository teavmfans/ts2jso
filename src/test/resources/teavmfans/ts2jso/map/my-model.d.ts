declare class Node { readonly text: string | undefined; eq(other: Node): boolean; child(index: number): Node | null; }
type Attrs = { readonly [attr: string]: any };
type DOMNode = InstanceType<typeof window.Node>;
declare class Hidden { go(): void; }
declare function parse(dom: DOMNode, done: (n: Node) => void): Hidden;
export { Node, parse };
export type { Attrs };
