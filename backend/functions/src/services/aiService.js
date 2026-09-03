const GEMINI_MODEL_CANDIDATES = [
  process.env.GEMINI_MODEL,
  'gemini-3.5-flash',
  'gemini-2.5-flash',
  'gemini-2.0-flash',
].filter(Boolean);

let geminiResolvedModel = null;

async function callGemini(body, label) {
  const geminiKey = process.env.GEMINI_API_KEY;
  if (!geminiKey) throw new Error('Gemini not configured');

  const ordered = geminiResolvedModel
    ? [geminiResolvedModel, ...GEMINI_MODEL_CANDIDATES.filter((m) => m !== geminiResolvedModel)]
    : GEMINI_MODEL_CANDIDATES;

  if (ordered.length === 0) throw new Error('No Gemini model configured');

  let lastError = null;
  for (const model of ordered) {
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${geminiKey}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(25_000),
      }
    );

    if (response.status === 404) {
      console.error(
        `[gemini] model '${model}' returned 404 (retired or invalid) for ${label}. ` +
        `Set GEMINI_MODEL to a current id from ai.google.dev/gemini-api/docs/models.`
      );
      if (geminiResolvedModel === model) geminiResolvedModel = null;
      lastError = new Error(`Gemini model ${model} not found`);
      continue;
    }

    if (!response.ok) {
      throw new Error(`Gemini ${response.status}`);
    }

    const data = await response.json();
    const text = data.candidates?.[0]?.content?.parts?.[0]?.text;
    if (typeof text !== 'string' || !text.trim()) {
      throw new Error('Empty AI response');
    }

    if (geminiResolvedModel !== model) {
      console.log(`[gemini] using model '${model}'`);
      geminiResolvedModel = model;
    }
    return text.trim();
  }

  throw lastError || new Error('Gemini unavailable');
}

async function callOpenRouter(modelId, prompt, systemOverride, maxTokens = 1500) {
  const openrouterKey = process.env.OPENROUTER_API_KEY;
  if (!openrouterKey) throw new Error('OpenRouter API Key missing');

  const messages = [];
  if (systemOverride) {
    messages.push({ role: 'system', content: systemOverride });
  }
  messages.push({ role: 'user', content: prompt });

  const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${openrouterKey}`,
      'Content-Type': 'application/json',
      'HTTP-Referer': 'https://orbitara.app',
      'X-Title': 'Orbitara',
    },
    body: JSON.stringify({
      model: modelId,
      messages,
      max_tokens: maxTokens,
      temperature: 0.7
    }),
    signal: AbortSignal.timeout(45_000),
  });

  if (!response.ok) {
    throw new Error(`OpenRouter ${response.status}`);
  }

  const data = await response.json();
  const text = data.choices?.[0]?.message?.content;
  
  if (typeof text !== 'string' || !text.trim()) {
    throw new Error('Empty AI response from OpenRouter');
  }

  return text.trim();
}

/**
 * Resolves the AI model based on task type and tier, ensuring 60% profit margin.
 */
function resolveModel(taskType, isPremium) {
  if (taskType === 'horoscope') {
    return 'openai/gpt-4o';
  }
  if (isPremium) {
    if (taskType === 'chat' || taskType === 'reading') return 'openai/gpt-4o';
    return 'google/gemini-2.5-flash';
  } else {
    if (taskType === 'chat' || taskType === 'reading') return 'openai/gpt-4o-mini';
    return 'google/gemini-2.5-flash';
  }
}

/**
 * Handles oracle AI response generation with context injection and smart routing.
 */
async function generateOracleResponse({ prompt, systemOverride, isPremium, modelOverride, taskType = 'chat', userProfile = {} }) {
  const modelToUse = modelOverride || resolveModel(taskType, isPremium);
  
  const profileContext = userProfile.profile_name 
    ? `User Profile:\n- Name: ${userProfile.profile_name}\n- Birth Date: ${userProfile.profile_birthYear || 'YYYY'}-${userProfile.profile_birthMonth || 'MM'}-${userProfile.profile_birthDay || 'DD'}\n- Time: ${userProfile.profile_birthTime || 'Unknown'}\n- Place: ${userProfile.profile_birthPlace || 'Unknown'}\n- Gender: ${userProfile.profile_gender || 'Unknown'}\n- Focus: ${userProfile.profile_coreFocus || 'Unknown'}\n\n`
    : '';

  const coreInstruction = "You are Orbitara — the user's razor-sharp, emotionally intelligent confidant and master astrologer. Speak with intimate warmth and authentic psychological acuity for thoughtful readers in Tier 1 countries (US, UK, Canada, Australia). Never use cheesy clichés, sycophantic praise, or robotic bulleted lists. Cut straight to the emotional truth, explain the planetary dynamics, and provide empowering, practical clarity.";

  const lengthRule = isPremium
    ? 'Premium depth: Provide a rich, substantial, immersive reading detailing planetary placements, transits, and concrete timing windows.'
    : 'Standard depth: Keep it substantial and engaging across distinct beats. Answer directly and perceptively.';

  const finalSystemOverride = `${profileContext}${coreInstruction}\n\n${systemOverride || ''}\n\n${lengthRule}`;

  try {
     return await callOpenRouter(modelToUse, prompt, finalSystemOverride);
  } catch (error) {
     console.error(`generateOracleResponse error with OpenRouter (${modelToUse}):`, error.message);
     // Fallback to Gemini if OpenRouter fails
     return await callGemini({
        contents: [{ role: 'user', parts: [{ text: prompt }] }],
        systemInstruction: { parts: [{ text: finalSystemOverride }] },
        generationConfig: { temperature: 0.7, maxOutputTokens: isPremium ? 1200 : 800 }
     }, 'generateOracleResponse-Fallback');
  }
}

module.exports = {
  callGemini,
  callOpenRouter,
  generateOracleResponse
};
