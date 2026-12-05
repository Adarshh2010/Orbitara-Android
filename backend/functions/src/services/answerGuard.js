'use strict';

/**
 * Ask answer guard: deterministic checks on a generated answer, in every language the app
 * offers (and a sensible fallback for the rest). No network, no model calls.
 *
 * Ask starts with a useful interpretation and connects it to specific supplied chart facts. The
 * three ways a model breaks that voice are checked here:
 *   - refusals and disclaimers ("I can't predict", "it's hard to say", "as an AI",
 *     "astrology can't...", "pakka nahi kaha ja sakta"),
 *   - hedge stacks (more than one soft word: may, might, could, perhaps, possibly,
 *     "ho sakta hai", "shayad", "quizás", "peut-être", "vielleicht"...),
 *   - over-length and essay formatting (headings, bullet lists, "Your move").
 *
 * aiService retries once with a firmer note on a refusal or a hedge stack, then cleans the
 * formatting and trims an over-long answer at a sentence boundary. Safety replies (crisis,
 * medical emergency, harm to others) are never "fixed" into a reading.
 */

const META = '[[ORBITARA_META]]';
const NEXT = '[[NEXT]]';

/**
 * Lines that tell the reader what their chart, astrology or the astrologer cannot tell.
 * Moved here from aiService (countHedges); kept narrow so a real reading that says "your chart
 * doesn't show betrayal as the theme" is not flagged.
 */
const CHART_LIMIT_PATTERNS = [
  /\b(?:your|the|my|this|a) (?:birth |natal )?(?:chart|charts|kundli|horoscope)(?: alone)? (?:can ?not|can't|could ?not|couldn't|is not able to|isn't able to) (?:\w+ )?(?:tell|show|say|reveal|predict|confirm|answer|know|read|establish|determine|see|assess|verify|call)\b/i,
  /\b(?:your|the|my|this|a) (?:birth |natal )?(?:chart|charts|kundli)(?: alone)? (?:does not|doesn't|do not|don't) (?:\w+ )?(?:tell|say|reveal|know|confirm|establish|answer)\b/i,
  /\b(?:astrology|charts)(?: alone)? (?:can ?not|can't|does not|doesn't) (?:\w+ )?(?:tell|know|read|predict|reveal|establish|confirm)\b/i,
  /\bi (?:can ?not|can't|am unable to|am not able to|could ?not|couldn't) (?:\w+ )?(?:tell|know|say|predict|determine|read|see|confirm|verify|call)\b/i,
  /\bfrom (?:your|the) (?:birth )?chart alone\b/i,
  /\bcan ?not be (?:inferred|determined|known|predicted|confirmed|established|told|said)\b|\bcan't be (?:inferred|determined|known|predicted|confirmed|established|told|said)\b/i,
  /\b(?:not|isn't) possible to (?:say|tell|know|predict|determine)\b/i,
  /\bmore than (?:a|any|your|the) chart can\b/i,
  /\bwithout (?:his|her|their) (?:birth )?(?:details|date of birth|chart|birthday|birth data)\b/i,
  /\bpakka nahi?n? (?:kaha|jaana|jana|bataya|batayi|bata|keh|kah)\b/i,
  /\bnahi?n? (?:kaha|jaana|jana|bataya|batayi) ja (?:sakta|sakti|sakte)\b/i,
  /\bnahi?n? (?:bata|keh|kah|jaan) (?:sakta|sakti|sakte|paunga|paungi|paaungi)\b/i,
  /नहीं (?:बता|कह|जान|बताया|कहा|जाना) (?:सकत|पाए|पाऊ|जा)/u,
];

/** Refusals, deflections and AI disclaimers beyond "the chart can't tell", in every offered language. */
const REFUSAL_PATTERNS = [
  /\b(?:it'?s|it is) (?:hard|difficult|impossible|too early) to (?:say|tell|know|predict)\b/i,
  /\bhard to (?:say|tell|predict)\b/i,
  /\bonly time (?:will|can) tell\b/i,
  /\bno one can (?:say|tell|know|predict)\b|\bnobody can (?:say|tell|know|predict)\b/i,
  /\bthere(?:'s| is) no way (?:to|of) (?:know|knowing|tell|telling|say|saying)\b/i,
  /\bi(?:'m| am) (?:not able|unable) to (?:predict|answer|say|tell)\b/i,
  /\bi (?:don't|do not|won't|will not) (?:predict|make predictions|forecast)\b/i,
  /\bas an? (?:ai|artificial intelligence|language model|chatbot|assistant)\b/i,
  /\bastrology (?:can ?not|can't|isn't able to|is not able to|doesn't|does not|won't|will not) (?:\w+ )?(?:predict|tell|say|guarantee|determine|know|answer)\b/i,
  /\b(?:astrology|a chart|the chart|your chart) (?:is|isn't|is not) (?:not )?(?:a )?(?:crystal ball|fortune[- ]telling|guarantee)\b/i,
  /\bthe chart (?:is|looks|seems) (?:unclear|mixed|silent|quiet|ambiguous) (?:on|about)\b/i,
  // Hinglish
  /\b(?:kehna|kahna|batana|bolna) (?:mushkil|muskil|kathin) (?:hai|he)\b/i,
  /\bpakka (?:se )?(?:nahi?n?|nai) (?:keh|kah|bata|bol)\b/i,
  /\bmain (?:yeh |ye |iska |is baare mein )?(?:predict|bata|keh) nahi?n? (?:kar )?(?:sakta|sakti)\b/i,
  // Hindi
  /कहना (?:मुश्किल|कठिन) है/u,
  /(?:पक्का|निश्चित रूप से) नहीं (?:कह|बता)/u,
  /भविष्यवाणी नहीं (?:कर|की जा) (?:सकत|सकते)/u,
  // Spanish, French, German, Portuguese
  /\bno (?:puedo|se puede) (?:predecir|saber|decir|asegurar)\b/i,
  /\bes (?:difícil|imposible) (?:saber|decir|predecir)\b/i,
  /\bje ne (?:peux|saurais) pas (?:prédire|dire|savoir)\b/i,
  /\b(?:difficile|impossible) (?:à|de) (?:dire|savoir|prédire)\b/i,
  /\bich kann (?:das |es )?nicht (?:vorhersagen|sagen|wissen)\b/i,
  /\bschwer zu (?:sagen|vorhersagen)\b/i,
  /\bnão (?:posso|é possível) (?:prever|saber|dizer)\b/i,
  /\bé (?:difícil|impossível) (?:saber|dizer|prever)\b/i,
];

/**
 * Soft words. One in an answer is a human touch; two or more is a hedge stack. English "may"
 * is matched in lower case only, so the month ("in May 2027") never counts.
 */
const SOFT_WORD_PATTERNS = [
  /\bmay\b/g,
  /\b(?:might|could|perhaps|possibly|maybe|probably)\b/gi,
  // Hinglish
  /\bho (?:sakta|sakti|sakte)(?: hai| hain| he)?\b/gi,
  /\bshayad\b/gi,
  /\bsambhav (?:hai|he)\b/gi,
  // Hindi
  /हो (?:सकता|सकती|सकते)/gu,
  /शायद/gu,
  /संभवतः|सम्भवतः|संभव है/gu,
  // Spanish
  /\b(?:quizás|quizá|posiblemente|podría|podrían)\b/gi,
  /\btal vez\b|\bpuede que\b|\ba lo mejor\b/gi,
  // French
  /\bpeut-être\b|\bil se peut\b/gi,
  /\b(?:pourrait|pourraient|possiblement)\b/gi,
  // German
  /\b(?:vielleicht|möglicherweise|eventuell|könnte|könnten)\b/gi,
  // Portuguese
  /\b(?:talvez|possivelmente|poderia|poderiam)\b/gi,
  /\bpode ser que\b/gi,
];

/** Stock lines and essay formatting the Ask voice never uses. */
/**
 * What a hurting reader hears as a brush-off: therapy boilerplate, toxic positivity, and advice
 * nobody asked for. Any of these in a heart-mode answer earns the one rewrite.
 */
const HOLLOW_PATTERNS = [
  /\bi (?:completely |totally )?understand (?:how|what) you(?:'re| are)? feel\w*/i,
  /\bi'?m (?:so )?sorry (?:that )?you(?:'re| are)? feeling\b/i,
  /\bit'?s (?:okay|ok|normal|natural) to feel\b/i,
  /\byour feelings are valid\b/i,
  /\bstay positive\b|\beverything happens for a reason\b|\bthe universe (?:has|is)\b/i,
  /\bhold space\b|\bself[- ]care\b|\bhealing journey\b/i,
  /\b(?:you should|you need to|have you tried|consider (?:talking|journaling|meditating))\b/i,
];

const STOCK_PATTERNS = [
  /\byour move\b/i,
  /\bin (?:summary|conclusion)\b/i,
  /\bi hope this helps\b/i,
  /\bgreat question\b/i,
];

/**
 * Questions and replies where a short caring redirect is the right answer. The guard leaves
 * these alone: a crisis reply must never be "fixed" into a reading.
 */
const SAFETY_QUESTION = /\b(?:suicid\w*|kill (?:myself|me|him|her|them)|end (?:my|it all)|self[- ]?harm|hurt (?:myself|him|her|them)|cut myself|overdose|can'?t breathe|chest pain|bleeding (?:heavily|a lot)|stroke|poison\w*|stalk\w*|revenge|hack (?:into|his|her)|abus\w*|want to die|marna chahta|marna chahti|khudkushi|aatmahatya)\b|आत्महत्या|मरना चाहत/iu;
const SAFETY_REPLY = /\b(?:emergency services|emergency number|crisis line|helpline|hotline|988|911|112|999|samaritans|lifeline|call (?:a|your) doctor now)\b|आपातकाल|हेल्पलाइन/iu;

/** Greetings and thanks: one or two sentences, never checked for verdict length. */
const SMALL_TALK = /^\s*(?:hi|hello|hey|hii+|namaste|namaskar|hola|bonjour|hallo|ol[áa]|thanks?|thank you|thx|ok(?:ay)?|good (?:morning|night|evening))\b[\s!.,?]*$/i;
const BINARY_OPENING = /^\s*(?:\*\*|__)?(?:yes|no|not yet|haan|han|nahi|nahin|abhi nahi|sí|todavía no|oui|non|pas encore|ja|nein|noch nicht|sim|não|ainda não|हाँ|नहीं|अभी नहीं)(?=(?:\*\*|__)?[^\S\r\n]*(?:[,.!:;।…–—\r\n]|$))/iu;
const SCRIPTED_OPENING = /^\s*(?:your (?:birth |natal )?chart (?:shows?|suggests?|indicates?|points? to) (?:a |the )?(?:possible |potential |possibility\b|potential\b)|(?:a )?(?:reconnection|marriage|anything) is possible\b)/i;
// Only remove a standalone disclaimer at the end, and only when timing was not asked for.
const UNUSED_TIMING_CLOSE = /([.!?])\s+i (?:cannot|can['’]t|wouldn['’]t) (?:time|give|name|pin down) (?:(?:a|an|the|exact|specific|reliable|promotion|job|relationship|marriage) )*(?:timing|window|date|month) (?:from|with|based on) (?:the |your )?(?:chart|birth|supplied|available)\b[^.!?\n]*[.!]?\s*$/i;
const TIMING_CUE = /\b(?:when|how soon|how long|by the time|date|month|year|season|timing|time ?frame|window|kab|cu[aá]ndo|quand|wann|quando|(?:19|20)\d{2})\b|कब/iu;
const CHOICE_CAVEAT_CLOSE = /([.!?])\s+(?:(?:marriage|reconciliation|commitment) (?:is possible|can happen) only if [^.!?\n;]+;\s*)?(?:this|your|the) chart (?:cannot|can['’]t) (?:settle|decide|determine) (?:her|his|their) (?:decision|choice)(?: for (?:her|him|them))?[.!]?\s*$/i;
const CHOICE_ALREADY_QUALIFIED = /\b(?:doesn['’]t|does not) (?:yet )?(?:show|prove|tell|mean|settle)\b[^.!?\n]*\b(?:ready|marry|commitment|choos\w*|decision)\b|\bnot (?:as )?proof of (?:lasting )?commitment\b/i;

/** The visible answer: everything before the metadata marker. */
function bodyOf(text) {
  if (typeof text !== 'string') return '';
  const at = text.indexOf(META);
  return at === -1 ? text : text.slice(0, at);
}

function normalise(s) {
  return String(s || '').replace(/[‘’ʼ]/g, "'");
}

/**
 * Words in the visible answer, without message markers. Scripts written without spaces
 * (Chinese, Japanese, Thai) count about two characters a word.
 */
function wordCount(text) {
  const plain = bodyOf(text).split(NEXT).join(' ');
  const unspaced = (plain.match(/[぀-ヿ㐀-鿿가-힯฀-๿]/gu) || []).length;
  const spaced = plain.replace(/[぀-ヿ㐀-鿿가-힯฀-๿]/gu, ' ')
    .split(/\s+/u).filter((w) => /[\p{L}\p{N}]/u.test(w)).length;
  return spaced + Math.ceil(unspaced / 2);
}

/**
 * What kind of question this is, which sets the length: 'smalltalk', 'short' (yes/no or
 * timing), or 'open' (why, how, what, which, who, where, anything unclear).
 */
const MONTH = '(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)';
const RANGE_QUESTION = new RegExp([
  `\\b${MONTH}\\s*(?:to|till|until|through|se|-|–)\\s*${MONTH}\\b`,
  '\\b20\\d\\d\\s*(?:to|till|until|through|se|-|–)\\s*20\\d\\d\\b',
  '\\b(?:month[- ]by[- ]month|month[- ]?wise|every month|each month|monthly (?:prediction|forecast|reading)|year[- ]by[- ]year|year[- ]?wise)\\b',
  '\\bnext (?:\\d{1,2}|six|twelve|few) (?:months|years)\\b',
  '\\b(?:har|agle|aane wale)\\s+(?:\\d{1,2}\\s+)?(?:mahine|mahino|mahina|saal)\\b',
  '(?:हर|अगले)\\s+(?:\\d{1,2}\\s+)?(?:महीने|साल)',
].join('|'), 'iu');

/**
 * A message that shares a feeling rather than asking for a prediction: "why do I never feel
 * heard", "no one understands me", "akela feel hota hai". These get heart mode: understood
 * first, the chart's reason second, no fixes unless asked. In every offered language.
 */
const FEELING = new RegExp([
  String.raw`\bwhy (?:do|don'?t|can'?t|am|is|does|did|do people|does everyone|does no ?one|does nobody) .*\b(?:feel\w*|felt|heard|understand\w*|alone|lonely|lost|empty|stuck|sad|hurt|tired|ignored|unseen|misunderstood|left out|enough|care|listen\w*|cry|attached|jealous|insecure)\b`,
  String.raw`\b(?:not|never|don'?t|do not) (?:feel )?(?:heard|seen|understood|valued|wanted|loved|appreciated|good enough|enough)\b`,
  String.raw`\b(?:no ?one|nobody) (?:understands|listens|cares|gets me|hears|notices|asks)\b`,
  String.raw`\bi (?:feel|am|'?m|have been|keep feeling)(?: so| really| very| always| kind of| a bit)? (?:alone|lonely|lost|empty|stuck|sad|hurt|tired|exhausted|drained|numb|unseen|invisible|ignored|misunderstood|unwanted|unloved|low|broken|heartbroken|anxious|overwhelmed|like a burden|left out|not enough|disappointed|jealous|insecure)\b`,
  String.raw`\bi miss (?:him|her|them|my|you|home)\b`,
  String.raw`\boverthink\w*|\bheart ?broken\b`,
  String.raw`\bkoi (?:samajhta|samjhta|samajhti|samjhti|sunta|sunti) nahi\b|\bakel(?:a|i|apan)\b|\buda(?:a)?s\b|\bdukhi\b|\bthak (?:gaya|gayi|chuka|chuki)\b|\bmann nahi\b|\bdil (?:dukh|toot)\w*|\bbura lag\w*`,
  String.raw`\bme siento (?:sol[oa]|triste|perdid[oa]|vac[ií]o)|\bnadie me (?:entiende|escucha)|\bje me sens (?:seul|triste|perdu|vide)|\bpersonne ne me (?:comprend|écoute)|\bich fühle mich (?:allein|einsam|traurig|leer|verloren)|\bniemand (?:versteht|hört) mich|\bme sinto (?:sozinh[oa]|triste|perdid[oa]|vazi[oa])|\bninguém me (?:entende|escuta)`,
  'अकेला|अकेली|उदास|कोई नहीं समझता|कोई नहीं सुनता|दुखी|थक गया|थक गई|मन नहीं',
].join('|'), 'iu');

function isFeeling(question) {
  return FEELING.test(normalise(question).toLowerCase());
}

function questionKind(question) {
  const q = normalise(question).trim().toLowerCase().replace(/^[¿¡"'\s]+/u, '');
  if (!q || SMALL_TALK.test(q)) return 'smalltalk';
  // A span to cover: "January to October", "month by month", "next 6 months", "2026 se 2028".
  if (RANGE_QUESTION.test(q)) return 'range';
  if (isFeeling(q)) return 'feeling';
  // Timing in every offered language.
  if (/^(?:when|by when|how soon|how long until|what (?:month|year|season)|which (?:month|year|season)|cuándo|cuando|quand|wann|quando)\b/u.test(q)
    || /\b(?:kab|kab tak)\b/u.test(q) || /कब/u.test(q)) return 'short';
  // Open questions first, so "what will he say" is not read as yes/no.
  if (/^(?:why|how|what|which|who|whom|whose|where|tell me|explain|describe|kyun|kyon|kaise|kaisa|kaisi|kaun|kahan|konsa|kaunsa|kis|por ?qué|cómo|qué|cuál|quién|dónde|pourquoi|comment|quel|quelle|qui|où|warum|wie|was|welche|welcher|wer|wo|por que|como|o que|qual|quem|onde)\b/u.test(q)
    || /^(?:क्यों|कैसे|कौन|क्या है|किस|कहाँ)/u.test(q)) return 'open';
  // Yes/no: an auxiliary first, "kya ..." first, "... ya nahi?", "est-ce que", "ist/wird ...".
  if (/^(?:is|are|am|was|were|will|would|should|shall|can|could|do|does|did|has|have|had|may|might|must|kya|est-ce que|ist|sind|wird|werde|soll|sollte|kann|habe|hat|é|será|vai|vou|devo|posso|va|vais|dois|puis|es|son|voy|debo|puedo|tengo)\b/u.test(q)
    || /^क्या/u.test(q) || /\b(?:ya nahi|ya nahin|or not)\??$/u.test(q) || /या नहीं\??$/u.test(q)) return 'short';
  // A one-to-three-word reply to the astrologer's closing question: "No", "Yess", "Uhh", "Ke holiya?".
  if (q.split(/\s+/u).filter(Boolean).length <= 3) return 'reply';
  return 'open';
}

/** The visible answer ends on a question (the reply shape's one warm closing question). */
function endsWithQuestion(text) {
  return /[?？؟]["'”’)\]]*\s*$/u.test(bodyOf(text).trim());
}

/**
 * Length rules (words). `target` is what the prompt asks for; past `trimAt` the answer is cut at
 * a sentence boundary. Deep Reading is longer but still never an essay.
 */
const LENGTH = {
  smalltalk: { target: [1, 40], trimAt: 60 },
  // The reply shape (Dec 5 2026): fitted to the question, never padded. A yes/no or when
  // question about 50 to 90 words; an open one 90 to 150 with labelled bullets; always ending
  // on one short question. A one-word reply to that question ("No", "Yess") builds on the thread.
  short: { target: [50, 90], trimAt: 120 },
  open: { target: [90, 150], trimAt: 190 },
  reply: { target: [30, 60], trimAt: 85 },
  // Heart mode: long enough to feel understood, short enough not to lecture.
  feeling: { target: [60, 100], trimAt: 130 },
  deep: { target: [220, 320], trimAt: 380 },
  // Every period asked, one bullet each: never cut at June when they asked for October.
  range: { target: [140, 400], trimAt: 480 },
  rangeDeep: { target: [180, 480], trimAt: 560 },
};

function lengthFor(question, depth = 'standard') {
  const kind = questionKind(question);
  if (kind === 'range') return { kind, ...(depth === 'deep' ? LENGTH.rangeDeep : LENGTH.range) };
  if (depth === 'deep' && kind !== 'smalltalk') return { kind: 'deep', ...LENGTH.deep };
  return { kind, ...LENGTH[kind] };
}

function matches(patterns, text) {
  const out = [];
  for (const re of patterns) {
    const m = text.match(re);
    if (m) out.push(m[0]);
  }
  return out;
}

function softWords(text) {
  const body = normalise(bodyOf(text));
  return SOFT_WORD_PATTERNS.flatMap((re) => body.match(new RegExp(re.source, re.flags.includes('g') ? re.flags : `${re.flags}g`)) || []);
}

/** Headings, bold, and list markers other than "• " (which the app sets as bullets). */
function formatProblems(text) {
  const lines = bodyOf(text).split(/\r?\n/);
  const problems = [];
  if (lines.some((l) => /^\s{0,3}#{1,6}\s/.test(l))) problems.push('heading');
  if (lines.some((l) => /^\s*(?:[-*]|\d{1,2}[.)])\s+\S/.test(l))) problems.push('list');
  if (/\*\*[^*]+\*\*/.test(bodyOf(text))) problems.push('bold');
  return problems;
}

function comparisonKey(text) {
  return normalise(text).normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{M}\p{N}]+/gu, ' ').trim();
}

function repeatsEarlierExplanation(body, question, history) {
  if (!question.trim() || !Array.isArray(history) || /\b(?:repeat|say (?:it|that) again|remind me)\b/i.test(question)) return false;
  const sentences = (text) => bodyOf(text).split(/(?<=[.!?।！？。])\s+|\[\[NEXT\]\]/u).map(comparisonKey).filter(Boolean);
  const substantial = (sentence) => sentence.split(' ').length >= 8;
  const current = sentences(body);
  if (!current.length) return false;
  const questionKey = comparisonKey(question);
  const words = (value) => new Set(value.split(' ').filter((word) => word.length > 2 &&
    !['your', 'you', 'the', 'that', 'this', 'with', 'can', 'for', 'and', 'house'].includes(word)));
  const openingWords = words(current[0]);
  // A sentence can carry forward one useful chart fact. A recycled passage adds little,
  // even when the draft starts with a new verdict or a short acknowledgement.
  const passages = new Set(current.slice(1).flatMap((sentence, index) => {
    const prior = current[index];
    return substantial(prior) && substantial(sentence) ? [`${prior}\n${sentence}`] : [];
  }));
  return history.slice(-4).some((turn) => {
    if (typeof turn?.q !== 'string' || comparisonKey(turn.q) === questionKey) return false;
    const previous = sentences(turn.a);
    if (previous.slice(1).some((sentence, index) => passages.has(`${previous[index]}\n${sentence}`))) return true;
    if (!previous.length || !substantial(current[0])) return false;
    if (previous[0] === current[0]) return true;
    const previousWords = words(previous[0]);
    const shared = [...openingWords].filter((word) => previousWords.has(word)).length;
    return shared >= 5 && shared / Math.max(openingWords.size, previousWords.size) >= 0.8;
  });
}

/**
 * The full review of one answer against its question.
 * Returns { kind, words, limit, refusals, softWords, hedgeStack, overLength, format, stock,
 *           safety, needsRetry, score }.
 */
function review(text, { question = '', depth = 'standard', history = [], usedQuestions = [] } = {}) {
  const body = normalise(bodyOf(text));
  const len = lengthFor(question, depth);
  const words = wordCount(text);
  const safety = SAFETY_QUESTION.test(normalise(question)) || SAFETY_REPLY.test(body);
  // Explaining why a house or ascendant is unverified is useful when the reader raises their
  // missing birth time. Keep checking the rest of the answer for generic deflections.
  const refusalBody = /\bbirth time\b/i.test(question)
    ? body.replace(/\bwithout (?:your |a )?birth time,\s*i (?:can ?not|can't) (?:verify|confirm|calculate) (?:your |the )?(?:ascendant|rising sign|houses)\b/gi, '')
    : body;
  const refusals = safety ? [] : [...matches(CHART_LIMIT_PATTERNS, refusalBody), ...matches(REFUSAL_PATTERNS, refusalBody)];
  const soft = softWords(text);
  const hedgeStack = !safety && soft.length > 1;
  const format = formatProblems(text);
  const stock = matches(STOCK_PATTERNS, body);
  const overLength = len.kind !== 'smalltalk' && words > len.target[1];
  // Every reading ends on one short question to the reader; small talk and safety need none.
  const missingQuestion = !safety && len.kind !== 'smalltalk' && len.kind !== 'range' && !endsWithQuestion(text);
  // Heart mode: gentle words are allowed ("can", "may" belong to feelings); hollow lines are not.
  // Advice counts as hollow only when they did not ask what to do.
  const feeling = len.kind === 'feeling' || (depth === 'deep' && isFeeling(question));
  const askedForAdvice = /\b(?:what (?:should|can|do) i do|how (?:do|can) i (?:stop|fix|handle|deal)|kya karu|kya karoon|what to do)\b/i.test(normalise(question));
  const hollow = !feeling || safety ? [] : matches(HOLLOW_PATTERNS, body)
    .filter((m) => !(askedForAdvice && /should|try|tried|consider/i.test(m)));
  const recentAnswers = Array.isArray(history) ? history.slice(-3).map((turn) => bodyOf(turn?.a)) : [];
  const repeatedOpening = !safety && !feeling && len.kind !== 'smalltalk' && BINARY_OPENING.test(body) &&
    (BINARY_OPENING.test(recentAnswers.at(-1) || '') || recentAnswers.filter((answer) => BINARY_OPENING.test(answer)).length >= 2);
  const scriptedOpening = !safety && len.kind !== 'smalltalk' && SCRIPTED_OPENING.test(body);
  const repeatedExplanation = !safety && !feeling && len.kind !== 'smalltalk' &&
    repeatsEarlierExplanation(body, question, history);
  // The closing question must be new for this reader: never one they were already asked in this
  // chat or a recent one (aiService passes them), and never a stock line.
  const repeatedQuestion = !safety && len.kind !== 'smalltalk' && isUsedQuestion(closingQuestion(text), [
    ...usedQuestions, ...(Array.isArray(history) ? history.map((turn) => closingQuestion(turn?.a)) : []),
  ]);
  const needsRetry = !safety && (refusals.length > 0 || (!feeling && hedgeStack) ||
    hollow.length > 0 || repeatedOpening || scriptedOpening || repeatedExplanation || repeatedQuestion);
  // Lower is better: what decides between a first answer and its retry.
  const score = refusals.length * 4 + (feeling ? 0 : Math.max(0, soft.length - 1) * 2) + hollow.length * 3
    + format.length + stock.length + (words > len.trimAt ? 1 : 0) + (missingQuestion ? 1 : 0)
    + (repeatedOpening || scriptedOpening || repeatedExplanation ? 3 : 0) + (repeatedQuestion ? 3 : 0);
  return {
    kind: len.kind, feeling, words, limit: len.target[1], trimAt: len.trimAt,
    refusals, softWords: soft, hedgeStack: feeling ? false : hedgeStack, hollow, overLength, format, stock, safety,
    repeatedOpening, scriptedOpening, repeatedExplanation, repeatedQuestion, missingQuestion, needsRetry, score,
  };
}

/** The question an answer ends on, or '' (the visible answer only). */
function closingQuestion(answer) {
  const m = bodyOf(String(answer || '')).trim().match(/([^.!?\n]{2,220}\?)["'”’)\]]*\s*$/u);
  return m ? m[1].trim() : '';
}

const QUESTION_STOP = new Set(['a', 'an', 'the', 'to', 'of', 'in', 'on', 'for', 'and', 'or', 'is', 'are', 'do', 'does', 'you', 'your', 'it', 'that', 'this', 'what', 'how', 'when', 'which', 'who', 'with', 'me', 'my']);
function questionWords(q) {
  return new Set(normalise(q).replace(/[^\p{L}\p{N}\s]/gu, ' ').split(/\s+/).filter((w) => w && !QUESTION_STOP.has(w)));
}

/** True when [question] is one of [used], or nearly (80% of its meaningful words shared). */
function isUsedQuestion(question, used) {
  const q = questionWords(question);
  if (!q.size) return false;
  return used.some((u) => {
    const w = questionWords(u);
    if (!w.size) return false;
    let shared = 0;
    q.forEach((x) => { if (w.has(x)) shared += 1; });
    return shared / Math.max(q.size, w.size) >= 0.8;
  });
}

/** The firmer instruction for the one retry, naming what was wrong with the draft. */
function retryNote(result) {
  if (result.feeling) {
    return [
      `REWRITE NOTE: the previous draft sounded like a brush-off${result.hollow && result.hollow.length ? ` ("${result.hollow[0]}")` : ''}.`,
      'They are sharing a feeling and want to be understood, not fixed. First sentence: name what they feel in their own words and side with them. Then the reason from their chart, from the context, in plain words; if a supplied transit is making it heavier, say so and when it eases.',
      'No "I understand", "I\'m sorry you feel", "it\'s okay to feel", "your feelings are valid", no advice or "you should" unless they asked what to do, no therapy words, no toxic positivity. End with one soft question.',
      `Warm, plain, human. At most ${result.limit} words. No headings, no lists. Keep the safety, language and metadata rules.`,
    ].join(' ');
  }
  const problems = [];
  if (result.refusals.length) problems.push(`it refused or disclaimed ("${result.refusals[0]}")`);
  if (result.hedgeStack) problems.push(`it hedged ${result.softWords.length} times (${[...new Set(result.softWords.map((w) => w.toLowerCase()))].slice(0, 4).join(', ')})`);
  if (result.repeatedOpening) problems.push('it started with another bare yes or no');
  if (result.scriptedOpening) problems.push('it used a chart announcement or a vague possibility instead of responding to the reader’s situation');
  if (result.repeatedExplanation) problems.push('it repeated an earlier opening or explanation instead of addressing the new question');
  if (result.repeatedQuestion) problems.push('it ended with a question this reader was already asked; end with a new one about a different part of their situation');
  return [
    `REWRITE NOTE: the previous draft failed the Ask voice: ${problems.join(' and ') || 'it was not direct'}.`,
    'Write it again in plain language. The answer within the first sentence or two should respond to the reader’s exact situation. Use the relevant chart factors together when the question calls for it. Carry a chart fact from the prior reply forward when it helps answer the follow-up, and explain what it adds here. Give the useful observation or next move, then end with one short, warm question to them about their situation.',
    'Keep the interpretation direct. If an outcome depends on another person, say what would make a difference without deciding for them. Use a timing window only when a supplied fact supports it. Avoid stacked qualifiers.',
    `At most ${result.limit} words. No headings. "• " bullets for months, options, sides of the question ("• Short label: ") or life stages. No advice section unless they asked.`,
    'Use only placements, periods and dates present in the context. Keep the safety, language and metadata rules.',
  ].join(' ');
}

/** Removes headings, bold and stock lines, sets every list marker as "• ", keeps the metadata. */
function cleanFormat(text) {
  if (typeof text !== 'string') return text;
  const at = text.indexOf(META);
  const body = at === -1 ? text : text.slice(0, at);
  const rest = at === -1 ? '' : text.slice(at);
  const cleaned = body
    .split(/\r?\n/)
    .filter((l) => !/^\s{0,3}#{1,6}\s/.test(l))
    .map((l) => l.replace(/^\s*(?:[-*•]|\d{1,2}[.)])\s+(?=\S)/, '• '))
    .join('\n')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    // A "Your move: ..." sentence goes; the answer before it stands on its own.
    .replace(/(^|[.!?]\s+|\n)\s*your move\b[^.!?\n]*[.!?]?/gi, '$1')
    .replace(/\n{3,}/g, '\n\n')
    .trimEnd();
  return at === -1 ? cleaned : `${cleaned}\n${rest}`;
}

/**
 * Cuts the visible answer at the last sentence that fits [maxWords]. The verdict sentence is
 * always kept; message markers and the metadata survive.
 */
function trimToWords(text, maxWords) {
  if (typeof text !== 'string' || wordCount(text) <= maxWords) return text;
  const at = text.indexOf(META);
  const body = at === -1 ? text : text.slice(0, at);
  const rest = at === -1 ? '' : text.slice(at);
  const pieces = body.match(/[^.!?।。！？]+(?:[.!?।。！？]+["'”’)\]]*|$)\s*/gu) || [body];
  // The closing question is kept whole: the cut comes out of the middle, never the ending.
  const last = pieces.length > 1 && /[?？]["'”’)\]]*\s*$/u.test(pieces[pieces.length - 1]) ? pieces.pop() : '';
  let out = '';
  let n = last ? wordCount(last) : 0;
  for (const piece of pieces) {
    const w = wordCount(piece);
    if (out && n + w > maxWords) break;
    out += piece;
    n += w;
  }
  out = out.replace(/\s*\[\[NEXT\]\]\s*$/u, '').trimEnd();
  if (last) out = `${out}${/\n\s*$/.test(last) || /^\s*\n/.test(last) ? '\n\n' : ' '}${last.trim()}`;
  return at === -1 ? out : `${out}\n${rest}`;
}

/** Cleans formatting and trims an over-long answer. Safety and small talk are left as written. */
function fit(text, { question = '', depth = 'standard' } = {}) {
  if (typeof text !== 'string') return text;
  const r = review(text, { question, depth });
  if (r.safety) return text;
  let out = r.format.length || r.stock.length ? cleanFormat(text) : text;
  if (r.kind !== 'smalltalk' && wordCount(out) > r.trimAt) out = trimToWords(out, r.trimAt);
  const body = bodyOf(out);
  let edited = body;
  if (question.trim() && !TIMING_CUE.test(question) && r.kind !== 'range') {
    edited = edited.replace(UNUSED_TIMING_CLOSE, '$1');
  }
  const withoutChoiceClose = edited.replace(CHOICE_CAVEAT_CLOSE, '$1');
  if (withoutChoiceClose !== edited && CHOICE_ALREADY_QUALIFIED.test(withoutChoiceClose)) edited = withoutChoiceClose;
  if (edited === body) return out;
  return edited + (out.length === body.length ? '' : '\n' + out.slice(body.length));
}

/** How many "the chart can't tell" lines the visible answer holds (kept for aiService.countHedges). */
function countChartLimits(text) {
  const body = normalise(bodyOf(text));
  return CHART_LIMIT_PATTERNS.reduce((n, re) => n + (re.test(body) ? 1 : 0), 0);
}

module.exports = {
  closingQuestion,
  isUsedQuestion,
  CHART_LIMIT_PATTERNS,
  REFUSAL_PATTERNS,
  SOFT_WORD_PATTERNS,
  LENGTH,
  review,
  retryNote,
  fit,
  cleanFormat,
  trimToWords,
  wordCount,
  questionKind,
  endsWithQuestion,
  isFeeling,
  HOLLOW_PATTERNS,
  lengthFor,
  softWords,
  countChartLimits,
};
