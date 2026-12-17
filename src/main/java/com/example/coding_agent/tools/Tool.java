
package com.example.coding_agent.tools;

import java.util.Map;

public interface Tool {

    /** Name Claude uses to call it, e.g. "readFile". */
    String name();

    /** Tells Claude WHEN to use it. Claude reads this, so write it carefully. */
    String description();

    /** JSON Schema of the arguments, sent to Claude with the tool definition. */
    String inputSchema();

    /** Runs the tool. Returns text for Claude. Never throws: errors come back as "ERROR: ...". */
    String execute(Map<String, Object> args);
}