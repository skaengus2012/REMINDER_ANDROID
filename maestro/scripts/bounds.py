#!/usr/bin/env python3
"""Find an element in a uiautomator hierarchy dump and print where it is.

Called by bounds.sh. Prints "x y" (the element's center), or with --edges
"left top right bottom", or with --all the center of every match. Exits with
status 1 when nothing matches.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS_PATTERN = re.compile(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")


def id_matches(node, wanted):
    # View ids are reported as "<package>:id/<name>", Compose test tags as the bare tag.
    resource_id = node.get("resource-id", "")
    return resource_id == wanted or resource_id.endswith(":id/" + wanted)


def has_text(node, text):
    return any(child.get("text") == text for child in node.iter("node"))


def parse_bounds(node):
    match = BOUNDS_PATTERN.fullmatch(node.get("bounds", ""))
    if match is None:
        raise ValueError("node has no bounds")
    return tuple(int(value) for value in match.groups())


def base_matches(node, element_id, text):
    if element_id is not None and not id_matches(node, element_id):
        return False
    if text is not None and node.get("text") != text:
        return False
    return True


def is_near(node, near_text, parents, element_id, text):
    # The row of an element is its closest ancestor-or-self that holds the text. It counts only
    # when that row holds no other element with the same id: in the Compose list the rows can sit
    # straight under the list, so the closest ancestor holding the text may be the whole list.
    row = node
    while row is not None and not has_text(row, near_text):
        row = parents.get(row)
    if row is None:
        return False
    return sum(1 for other in row.iter("node") if base_matches(other, element_id, text)) == 1


def find(root, element_id, text, near_text, focused):
    parents = {child: parent for parent in root.iter() for child in parent}
    found = []
    for node in root.iter("node"):
        if not base_matches(node, element_id, text):
            continue
        if focused and node.get("focused") != "true":
            continue
        if near_text is not None and not is_near(node, near_text, parents, element_id, text):
            continue
        found.append(node)
    return found


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dump", required=True, help="uiautomator hierarchy XML file")
    parser.add_argument("--id", dest="element_id", help="View resource id name or Compose test tag")
    parser.add_argument("--text", help="exact text of the element")
    parser.add_argument(
        "--near-text",
        help="keep elements in the row that holds this exact text (the closest ancestor-or-self holding it, "
        "when it holds no other element with the same id)",
    )
    parser.add_argument("--focused", action="store_true", help="keep only the element that has input focus")
    parser.add_argument("--index", type=int, default=0, help="0-based index among the matches")
    output = parser.add_mutually_exclusive_group()
    output.add_argument("--edges", action="store_true", help="print left top right bottom")
    output.add_argument("--all", action="store_true", help="print the center of every match")
    output.add_argument("--print-text", action="store_true", help="print the element's text instead of a position")
    args = parser.parse_args(argv)

    if args.element_id is None and args.text is None:
        parser.error("give --id or --text")

    try:
        root = ET.parse(args.dump).getroot()
    except (ET.ParseError, OSError) as error:
        # A cut or unreadable dump is "could not read the screen" (3), not "no element" (1).
        sys.stderr.write("bounds: could not read the dump %s: %s\n" % (args.dump, error))
        return 3
    found = find(root, args.element_id, args.text, args.near_text, args.focused)
    if args.all and found:
        for node in found:
            left, top, right, bottom = parse_bounds(node)
            print((left + right) // 2, (top + bottom) // 2)
        return 0
    if args.index < 0 or args.index >= len(found):
        sys.stderr.write(
            "bounds: no element for id=%s text=%s near-text=%s focused=%s index=%d (%d match(es))\n"
            % (args.element_id, args.text, args.near_text, args.focused, args.index, len(found))
        )
        return 1

    if args.print_text:
        print(found[args.index].get("text", ""))
        return 0
    try:
        left, top, right, bottom = parse_bounds(found[args.index])
    except ValueError as error:
        sys.stderr.write("bounds: %s\n" % error)
        return 3
    if args.edges:
        print(left, top, right, bottom)
    else:
        print((left + right) // 2, (top + bottom) // 2)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
