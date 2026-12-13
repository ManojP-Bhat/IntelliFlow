import React, { createContext, useContext, useState } from 'react';

// Pages tell the assistant what the student is looking at (a review result or a lesson),
// so that questions like "why is my complexity O(n²)?" can be answered about that exact result.
const Ctx = createContext({ ctx: null, setCtx: () => {} });

export function AssistantProvider({ children }) {
  const [ctx, setCtx] = useState(null);
  return <Ctx.Provider value={{ ctx, setCtx }}>{children}</Ctx.Provider>;
}

export const useAssistantContext = () => useContext(Ctx);
