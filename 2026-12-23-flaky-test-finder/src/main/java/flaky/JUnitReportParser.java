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

            Element rerun = first(testCase, "flakyFailure", "flakyError");
            Element failure = first(testCase, "failure", "error");
            if (rerun != null) {
                // Surefire reran this test: it failed first and passed later
                results.add(new TestResult(id, Outcome.FAILED, reasonOf(rerun)));
                results.add(new TestResult(id, Outcome.PASSED));
            } else if (failure != null) {
                results.add(new TestResult(id, Outcome.FAILED, reasonOf(failure)));
            } else if (first(testCase, "skipped") != null) {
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

    /** The message, or the first line of the stack trace when there is no message. */
    private static String reasonOf(Element failure) {
        String message = failure.getAttribute("message");
        String text = message.isBlank() ? failure.getTextContent() : message;
        return text.strip().lines().findFirst().orElse("");
    }

    private static Element first(Element testCase, String... tags) {
        for (String tag : tags) {
            NodeList found = testCase.getElementsByTagName(tag);
            if (found.getLength() > 0) {
                return (Element) found.item(0);
            }
        }
        return null;
    }
}
