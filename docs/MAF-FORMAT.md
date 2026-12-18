# MAF file format (version 1)

A `.maf` file is UTF-8 JSON describing one week of study tasks. It is only ever parsed as data.

```json
{
  "format": "MAF",
  "version": 1,
  "week": { "startDate": "2026-12-19", "endDate": "2026-12-25" },
  "tasks": [
    {
      "date": "2026-12-19",
      "type": "study",
      "subject": "Mathematics",
      "topic": "Functions",
      "startTime": "09:00",
      "durationMinutes": 60,
      "priority": "high",
      "targetExercises": 15,
      "goal": "Practice and review"
    }
  ]
}
```

Required: `format` = "MAF", `version` (1), `week.startDate`, `week.endDate` (YYYY-MM-DD), `tasks[]`.
Per task required: `date`, `startTime` (HH:mm), `durationMinutes` (1-1440), `subject` (unless `type` is "break").
Optional: `type` ("study" | "break"), `topic`, `priority` ("low" | "medium" | "high"), `targetExercises`, `goal`.
Files over 1 MB or with more than 1000 tasks are rejected. Existing tasks are never overwritten; imported tasks are added.
