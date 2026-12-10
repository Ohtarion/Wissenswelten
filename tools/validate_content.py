#!/usr/bin/env python3
"""Offline structural validator for the bundled Wissenswelten JSON curriculum."""

from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "assets" / "content"
DIFFICULTIES = {"BEGINNER", "INTERMEDIATE", "ADVANCED"}
SECTION_TYPES = {
    "CONCEPT", "DEFINITION", "FORMULA", "EXAMPLE",
    "EXPLANATION", "KEY_POINT", "WARNING", "APPLICATION",
}


def read_json(path: Path, issues: list[str]) -> dict | None:
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
        if not isinstance(value, dict):
            raise ValueError("JSON root must be an object")
        return value
    except (OSError, UnicodeError, json.JSONDecodeError, ValueError) as error:
        issues.append(f"{path.relative_to(ROOT)}: {error}")
        return None


def require_text(obj: dict, key: str, where: str, issues: list[str]) -> None:
    if not isinstance(obj.get(key), str) or not obj[key].strip():
        issues.append(f"{where}: required text '{key}' is missing")


def validate() -> list[str]:
    issues: list[str] = []
    root = read_json(ROOT / "manifest.json", issues)
    if root is None:
        return issues
    if root.get("schemaVersion") != 1:
        issues.append("manifest.json: unsupported schemaVersion")
    if not root.get("contentVersion"):
        issues.append("manifest.json: contentVersion is required")

    world_ids: set[str] = set()
    module_ids: set[str] = set()
    lesson_ids: set[str] = set()
    question_ids: set[str] = set()
    counts: dict[str, tuple[int, int]] = {}
    prerequisites: dict[str, list[str]] = {}

    worlds = root.get("worlds")
    if not isinstance(worlds, list) or not worlds:
        return issues + ["manifest.json: worlds must be a non-empty array"]

    for world in worlds:
        if not isinstance(world, dict):
            issues.append("manifest.json: world entries must be objects")
            continue
        world_id = world.get("id", "")
        if not world_id or world_id in world_ids:
            issues.append(f"manifest.json: missing or duplicate world id '{world_id}'")
        world_ids.add(world_id)
        for key in ("name", "description", "manifest"):
            require_text(world, key, f"world:{world_id}", issues)
        manifest_rel = world.get("manifest", "")
        if not manifest_rel or ".." in Path(manifest_rel).parts or Path(manifest_rel).is_absolute():
            issues.append(f"world:{world_id}: unsafe manifest path")
            continue
        world_manifest = read_json(ROOT / manifest_rel, issues)
        if world_manifest is None:
            continue
        if world_manifest.get("worldId") != world_id:
            issues.append(f"{manifest_rel}: worldId does not match root manifest")
        modules = world_manifest.get("modules")
        if not isinstance(modules, list) or not modules:
            issues.append(f"{manifest_rel}: modules must be a non-empty array")
            continue
        module_orders: set[int] = set()
        world_lesson_count = 0
        world_question_count = 0
        for module in modules:
            if not isinstance(module, dict):
                issues.append(f"{manifest_rel}: module entries must be objects")
                continue
            module_id = module.get("id", "")
            module_key = f"{world_id}/{module_id}"
            if not module_id or module_key in module_ids:
                issues.append(f"{manifest_rel}: missing or duplicate module id '{module_key}'")
            module_ids.add(module_key)
            if module.get("order") in module_orders:
                issues.append(f"{manifest_rel}: duplicate module order {module.get('order')}")
            module_orders.add(module.get("order"))
            for key in ("title", "description", "file"):
                require_text(module, key, f"module:{module_key}", issues)
            if module.get("difficulty") not in DIFFICULTIES:
                issues.append(f"module:{module_key}: invalid difficulty")
            file_rel = module.get("file", "")
            if not file_rel or ".." in Path(file_rel).parts or Path(file_rel).is_absolute():
                issues.append(f"module:{module_key}: unsafe file path")
                continue
            module_json = read_json(ROOT / file_rel, issues)
            if module_json is None:
                continue
            if module_json.get("id") != module_id or module_json.get("worldId") != world_id:
                issues.append(f"{file_rel}: module id/worldId does not match manifest")
            lessons = module_json.get("lessons")
            if not isinstance(lessons, list) or not lessons:
                issues.append(f"{file_rel}: lessons must be a non-empty array")
                continue
            expected_ids = module.get("lessonIds", [])
            actual_ids: list[str] = []
            lesson_orders: set[int] = set()
            for lesson in lessons:
                if not isinstance(lesson, dict):
                    issues.append(f"{file_rel}: lesson entries must be objects")
                    continue
                lesson_id = lesson.get("id", "")
                actual_ids.append(lesson_id)
                raw_prerequisites = lesson.get("prerequisites", [])
                if not isinstance(raw_prerequisites, list) or any(not isinstance(value, str) or not value.strip() for value in raw_prerequisites):
                    issues.append(f"lesson:{lesson_id}: prerequisites must be an array of non-empty lesson IDs")
                    raw_prerequisites = []
                prerequisites[lesson_id] = raw_prerequisites
                prerequisite_reason = lesson.get("prerequisiteReason", "")
                if raw_prerequisites and (not isinstance(prerequisite_reason, str) or not prerequisite_reason.strip()):
                    issues.append(f"lesson:{lesson_id}: prerequisites require a didactic reason")
                where = f"lesson:{lesson_id}"
                if not lesson_id or lesson_id in lesson_ids:
                    issues.append(f"{file_rel}: missing or duplicate lesson id '{lesson_id}'")
                lesson_ids.add(lesson_id)
                if lesson.get("worldId") != world_id or lesson.get("moduleId") != module_id:
                    issues.append(f"{where}: invalid world/module reference")
                for key in ("title", "subtitle", "symbol", "introduction"):
                    require_text(lesson, key, where, issues)
                if lesson.get("difficulty") not in DIFFICULTIES:
                    issues.append(f"{where}: invalid difficulty")
                if not isinstance(lesson.get("estimatedMinutes"), int) or lesson["estimatedMinutes"] <= 0:
                    issues.append(f"{where}: estimatedMinutes must be positive")
                order = lesson.get("order")
                if not isinstance(order, int) or order in lesson_orders:
                    issues.append(f"{where}: lesson order is missing or duplicated")
                lesson_orders.add(order)
                if not isinstance(lesson.get("xpPerCorrect"), int) or lesson["xpPerCorrect"] <= 0:
                    issues.append(f"{where}: xpPerCorrect must be positive")
                if not isinstance(lesson.get("completionBonus"), int) or lesson["completionBonus"] < 0:
                    issues.append(f"{where}: completionBonus must be non-negative")
                objectives = lesson.get("learningObjectives")
                if not isinstance(objectives, list) or not objectives:
                    issues.append(f"{where}: learningObjectives must be non-empty")
                elif any(not isinstance(item, dict) or not item.get("text", "").strip() for item in objectives):
                    issues.append(f"{where}: every objective needs text")
                sections = lesson.get("sections")
                if not isinstance(sections, list) or not sections:
                    issues.append(f"{where}: sections must be non-empty")
                else:
                    for section in sections:
                        if not isinstance(section, dict) or section.get("type") not in SECTION_TYPES:
                            issues.append(f"{where}: invalid section type")
                        elif not section.get("heading", "").strip() or not section.get("content", "").strip():
                            issues.append(f"{where}: sections need headings and content")
                if not isinstance(lesson.get("summary"), list) or not lesson["summary"]:
                    issues.append(f"{where}: summary must be non-empty")
                questions = lesson.get("questions")
                if not isinstance(questions, list) or not questions:
                    issues.append(f"{where}: questions must be non-empty")
                    questions = []
                for question in questions:
                    if not isinstance(question, dict):
                        issues.append(f"{where}: question entries must be objects")
                        continue
                    qid = question.get("id", "")
                    if not qid or qid in question_ids:
                        issues.append(f"{where}: missing or duplicate question id '{qid}'")
                    question_ids.add(qid)
                    if not question.get("prompt", "").strip() or not question.get("explanation", "").strip():
                        issues.append(f"question:{qid}: prompt and explanation are required")
                    answers = question.get("answers")
                    if not isinstance(answers, list) or len(answers) < 4:
                        issues.append(f"question:{qid}: at least four answers are required")
                        continue
                    if sum(bool(answer.get("isCorrect")) for answer in answers if isinstance(answer, dict)) != 1:
                        issues.append(f"question:{qid}: exactly one answer must be correct")
                    answer_ids = [a.get("id") for a in answers if isinstance(a, dict)]
                    if len(answer_ids) != len(set(answer_ids)):
                        issues.append(f"question:{qid}: answer IDs must be unique")
                    if any(not isinstance(a, dict) or not a.get("text", "").strip() for a in answers):
                        issues.append(f"question:{qid}: answer text is required")
                    if sum(not a.get("isCorrect", False) for a in answers if isinstance(a, dict)) < 2:
                        issues.append(f"question:{qid}: at least two distractors are required")
                sources = lesson.get("sources", [])
                if not isinstance(sources, list):
                    issues.append(f"{where}: sources must be an array")
                else:
                    for source in sources:
                        if not isinstance(source, dict) or not all(source.get(key) for key in ("title", "institution", "url")):
                            issues.append(f"{where}: source requires title, institution and URL")
                        elif not source["url"].startswith("https://"):
                            issues.append(f"{where}: source URL must use HTTPS")
                world_lesson_count += 1
                world_question_count += len(questions)
            if len(expected_ids) != len(set(expected_ids)) or set(expected_ids) != set(actual_ids):
                issues.append(f"{file_rel}: lessonIds in manifest do not match the module contents")
        counts[world_id] = (world_lesson_count, world_question_count)

    for lesson_id, required_ids in prerequisites.items():
        if len(required_ids) != len(set(required_ids)):
            issues.append(f"lesson:{lesson_id}: prerequisites contain duplicate IDs")
        for required_id in required_ids:
            if required_id == lesson_id:
                issues.append(f"lesson:{lesson_id}: a lesson cannot require itself")
            elif required_id not in lesson_ids:
                issues.append(f"lesson:{lesson_id}: unknown prerequisite '{required_id}'")

    state: dict[str, int] = {}
    cycle_members: set[str] = set()
    def visit(lesson_id: str, path: list[str]) -> None:
        if state.get(lesson_id) == 1:
            cycle_start = path.index(lesson_id) if lesson_id in path else 0
            cycle_members.update(path[cycle_start:])
            return
        if state.get(lesson_id) == 2:
            return
        state[lesson_id] = 1
        path.append(lesson_id)
        for required_id in prerequisites.get(lesson_id, []):
            if required_id in prerequisites:
                visit(required_id, path)
        path.pop()
        state[lesson_id] = 2

    for lesson_id in prerequisites:
        visit(lesson_id, [])
    for lesson_id in sorted(cycle_members):
        issues.append(f"lesson:{lesson_id}: prerequisite cycle detected")

    math_lessons, math_questions = counts.get("math", (0, 0))
    if len(module_ids) < 12:
        issues.append("catalog: expected 10 math modules plus chemistry and physics modules")
    if math_lessons < 30:
        issues.append(f"mathematics: expected at least 30 lessons, found {math_lessons}")
    if math_questions < 150:
        issues.append(f"mathematics: expected at least 150 questions, found {math_questions}")
    return issues


if __name__ == "__main__":
    problems = validate()
    if problems:
        print(f"Content validation failed with {len(problems)} issue(s):")
        for problem in problems:
            print(f"- {problem}")
        sys.exit(1)
    print("Content validation passed: worlds, manifests, prerequisite graph, sections and quiz rules are valid.")
