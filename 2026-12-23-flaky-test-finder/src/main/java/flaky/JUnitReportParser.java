package flaky;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Reads the JUnit XML format written by Surefire, Gradle and Playwright. */
public class JUnitReportParser {

    public List<TestResult> parse(Path report) throws IOException {
        NodeList cases;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // Reports come from outside the tool, so refuse DTDs and external entities
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            cases = factory.newDocumentBuilder().parse(report.toFile()).getElementsByTagName("testcase");
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Cannot read report " + report + ": " + e.getMessage(), e);
        }

        List<TestResult> results = new ArrayList<>();
        for (int i = 0; i < cases.getLength(); i++) {
            Element testCase = (Element) cases.item(i);
            String id = idOf(testCase);

            if (has(testCase, "flakyFailure") || has(testCase, "flakyError")) {
                // Surefire reran this test: it failed first and passed later
                results.add(new TestResult(id, Outcome.FAILED));
                results.add(new TestResult(id, Outcome.PASSED));
            } else if (has(testCase, "failure") || has(testCase, "error")) {
                results.add(new TestResult(id, Outcome.FAILED));
            } else if (has(testCase, "skipped")) {
                results.add(new TestResult(id, Outcome.SKIPPED));
            } else {
                results.add(new TestResult(id, Outcome.PASSED));
            }
        }
        return results;
    }

    /** Some tools leave out classname, so fall back to the suite name to keep ids distinct. */
    private static String idOf(Element testCase) {
        String owner = testCase.getAttribute("classname");
        if (owner.isEmpty() && testCase.getParentNode() instanceof Element suite) {
            owner = suite.getAttribute("name");
        }
        String name = testCase.getAttribute("name");
        return owner.isEmpty() ? name : owner + "." + name;
    }

    private static boolean has(Element testCase, String tag) {
        return testCase.getElementsByTagName(tag).getLength() > 0;
    }
}
