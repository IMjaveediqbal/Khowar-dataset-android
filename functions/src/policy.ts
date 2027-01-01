export const roles = ["VISITOR", "CONTRIBUTOR", "VALIDATOR", "EXPERT", "RESEARCHER", "MODERATOR", "DATA_STEWARD", "AUDITOR", "ADMIN", "SUPER_ADMIN"] as const;
export type Role = typeof roles[number];
export const contributors: Role[] = ["CONTRIBUTOR", "VALIDATOR", "EXPERT", "RESEARCHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"];
export const reviewers: Role[] = ["VALIDATOR", "EXPERT", "ADMIN", "SUPER_ADMIN"];
export const researchers: Role[] = ["RESEARCHER", "ADMIN", "SUPER_ADMIN"];
export const stages = ["RAW", "QUALITY_CHECKED", "COMMUNITY_VERIFIED", "EXPERT_VERIFIED", "RESEARCH_READY", "RELEASED"] as const;
export const rank: Record<Role, number> = { VISITOR: 0, CONTRIBUTOR: 10, VALIDATOR: 20, EXPERT: 30, RESEARCHER: 30, MODERATOR: 30, DATA_STEWARD: 40, AUDITOR: 40, ADMIN: 80, SUPER_ADMIN: 100 };
/** The report categories offered by the Android report dialog (ExploreScreen.ReportSubmissionDialog). */
export const reportCategories = ["INACCURATE_TRANSLATION", "COPYRIGHT_VIOLATION", "PRIVACY_CONCERN", "OFFENSIVE_CONTENT", "DUPLICATE_ENTRY"] as const;

/**
 * Who may see a record's content: reviewers, the record's owner, and everyone once it is
 * approved. listDataset returns a tombstone otherwise, and reportDataset treats the record
 * as missing, so a private record can be neither read nor flagged by other accounts.
 */
export function canViewRecord(role: Role, uid: string, record: { status?: unknown; ownerUid?: unknown }): boolean {
  return reviewers.includes(role) || record.status === "APPROVED" || record.ownerUid === uid;
}
export function canChangeRole(actor: Role, previous: Role, next: Role): boolean {
  // SUPER_ADMIN is bootstrap-only. Only SUPER_ADMIN may appoint ADMIN.
  if (previous === "SUPER_ADMIN" || next === "VISITOR" || next === "SUPER_ADMIN") return false;
  if (actor === "SUPER_ADMIN") return true;
  return actor === "ADMIN" && previous !== "ADMIN" && next !== "ADMIN";
}
export function canAdvance(role: Role, current: string, next: string): boolean {
  const index = stages.indexOf(current as typeof stages[number]);
  if (index < 0 || stages[index + 1] !== next) return false;
  if (next === "RELEASED") return ["ADMIN", "SUPER_ADMIN"].includes(role);
  if (next === "EXPERT_VERIFIED") return ["EXPERT", "ADMIN", "SUPER_ADMIN"].includes(role);
  if (next === "RESEARCH_READY") return ["DATA_STEWARD", "ADMIN", "SUPER_ADMIN"].includes(role);
  return reviewers.includes(role);
}
export const fields: Record<string, string[]> = {
  lexicon: ["khowarWord", "normalizedKhowarWord", "transliteration", "englishMeaning", "urduMeaning", "partOfSpeech", "grammaticalCategory", "definition", "pronunciation", "exampleSentenceKhowar", "exampleSentenceEnglish", "source", "isAiAssisted", "aiModelUsed"],
  sentences: ["khowarText", "normalizedText", "transliteration", "englishTranslation", "urduTranslation", "context", "source", "isAiAssisted"],
  speech: ["speakerPublicId", "speakerAgeGroup", "speakerGender", "isNativeSpeaker", "durationSeconds", "sampleRate", "channels", "format", "transcriptKhowar", "normalizedTranscript", "transliteration", "englishTranslation", "urduTranslation", "recordingEnvironment", "mediaPath"],
  stories: ["title", "khowarText", "transliteration", "englishTranslation", "urduTranslation", "category", "authorOrSpeaker", "source"],
  knowledge: ["type", "title", "khowarContent", "transliteration", "englishContent", "urduContent", "explanation", "source"],
  images: ["title", "description", "khowarLabel", "englishLabel", "culturalContext", "photographerOrSource", "mediaPath"]
};
export type ProfileFields = { displayName: string; username: string; region: string; bio: string };
export const usernamePattern = /^[A-Za-z0-9_.-]{2,32}$/;

/**
 * The one profile policy, shared by saveProfile (sign-up) and saveProfileDetails (the profile
 * screen). Values are trimmed before they are checked and stored. Sign-up may omit the
 * username; when one is given it follows the same rule as on the profile screen.
 */
export function validateProfile(data: Record<string, unknown> | undefined, requireUsername: boolean): { fields: ProfileFields } | { error: string } {
  const text = (key: string) => String(data?.[key] ?? "").trim();
  const fields = { displayName: text("displayName"), username: text("username"), region: text("region"), bio: text("bio") };
  if (fields.displayName.length < 2 || fields.displayName.length > 100) return { error: "Display name must be 2–100 characters." };
  if ((requireUsername || fields.username !== "") && !usernamePattern.test(fields.username)) return { error: "Username must use 2–32 letters, numbers, _, -, or ." };
  if (fields.region.length < 1 || fields.region.length > 100) return { error: "Region or community must be 1–100 characters." };
  if (fields.bio.length > 300) return { error: "About you must be 300 characters or fewer." };
  return { fields };
}

export function validatePayload(collection: string, data: Record<string, unknown>): string | null {
  if (!fields[collection]) return "Unknown collection";
  const numeric = new Set(['durationSeconds','sampleRate','channels']);
  const boolean = new Set(['isAiAssisted','isNativeSpeaker']);
  for (const key of fields[collection]) {
    const value=data[key];
    if(value === undefined || value === null) continue;
    if(numeric.has(key)) { if(typeof value !== 'number' || !Number.isFinite(value))return `${key} must be finite`; }
    else if(boolean.has(key)) { if(typeof value !== 'boolean')return `${key} must be boolean`; }
    else if(typeof value !== 'string')return `${key} must be text`;
  }
  // Collection is intentionally stored as RAW first. Missing linguistic metadata is valid
  // at collection time; validators/experts enrich it later instead of losing native data.
  const textField: Record<string, string> = { lexicon: "khowarWord", sentences: "khowarText", speech: "transcriptKhowar", stories: "khowarText", knowledge: "khowarContent", images: "khowarLabel" };
  if (collection !== "speech") {
    const text = data[textField[collection]];
    if (typeof text !== "string" || !text.trim() || text.length > (collection === "lexicon" ? 500 : 100000)) return "Invalid Khowar text";
  }
  if (collection === "speech") {
    const mediaPath = data.mediaPath;
    if (typeof mediaPath !== "string" || !mediaPath.trim()) return "Audio media is required";
  }
  if (!["speech"].includes(collection) && Object.values(data).some(v => typeof v === 'string' && v.length > 100000)) return "Text too long";
  if (collection === "lexicon" && typeof data.khowarWord === "string" && data.khowarWord.length > 500) return "Khowar word is too long";
  if (collection === "sentences" && typeof data.khowarText === "string" && data.khowarText.length > 100000) return "Sentence is too long";
  if (collection === "speech" && (typeof data.durationSeconds !== "number" || !Number.isFinite(data.durationSeconds) || data.durationSeconds <= 0 || data.durationSeconds > 3600)) return "Invalid audio duration";
  if (!['CC-BY-SA-4.0', 'CC-BY-4.0', 'CC-0', 'RESEARCH_ONLY'].includes(String(data.licenseId))) return "Invalid license";
  for (const key of ['dialectId', 'regionId']) if (typeof data[key] !== 'string' || !(data[key] as string).trim()) return `${key} required`;
  return null;
}

/** Validates a client media fingerprint against trusted Cloud Storage metadata. */
export function validateMediaIntegrity(
  expectedSize: unknown,
  expectedSha256: unknown,
  actualSize: unknown,
  actualSha256: unknown
): string | null {
  if (typeof expectedSize !== "number" || !Number.isSafeInteger(expectedSize) || expectedSize <= 0) return "Invalid media size";
  if (typeof expectedSha256 !== "string" || !/^[a-f0-9]{64}$/.test(expectedSha256)) return "Invalid media checksum";
  const storedSize = typeof actualSize === "number" ? actualSize : Number(actualSize);
  if (!Number.isSafeInteger(storedSize) || storedSize !== expectedSize) return "Media size mismatch";
  if (actualSha256 !== expectedSha256) return "Media checksum mismatch";
  return null;
}
