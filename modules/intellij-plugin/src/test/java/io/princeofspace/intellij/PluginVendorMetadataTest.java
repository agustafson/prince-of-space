package io.princeofspace.intellij;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.io.InputStream;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.assertj.core.api.Assertions.assertThat;

class PluginVendorMetadataTest {
    @Test
    void pluginDescriptorUsesTransferredVendorAndPreservesPluginId() throws Exception {
        try (InputStream descriptor = getClass().getResourceAsStream("/META-INF/plugin.xml")) {
            assertThat(descriptor).isNotNull();
            Document plugin = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(descriptor);

            assertThat(plugin.getElementsByTagName("id").item(0).getTextContent())
                    .isEqualTo("io.princeofspace.intellij");
            Element vendor = (Element) plugin.getElementsByTagName("vendor").item(0);
            assertThat(vendor.getTextContent()).isEqualTo("space-format");
            assertThat(vendor.getAttribute("url"))
                    .isEqualTo("https://github.com/space-format/prince-of-space");
        }
    }
}
