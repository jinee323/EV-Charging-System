
const API_BASE_URL = "https://ev-charging-system-spl4.onrender.com";
//const API_BASE_URL = "http://localhost:8080";

// Display current date in Malaysia time
document.getElementById("current-date").textContent =
    new Date().toLocaleDateString("en-MY", {
        timeZone: "Asia/Kuala_Lumpur",
        day: "numeric",
        month: "short",
        year: "numeric"
    });



let isDashboardLoading = false;
// All Ports modal data
let currentPorts = [];
let currentPortFilter = "All";
let expandedPortHistories = new Set();

// Load dashboard data from Java backend
async function loadDashboardData() {

    if (isDashboardLoading) {
        return;
    }

    isDashboardLoading = true;

    try {

        const response = await fetch(
            `${API_BASE_URL}/api/dashboard`
        );

        if (!response.ok) {
            throw new Error("Failed to load dashboard");
        }

        const data = await response.json();

        // Store the latest charging port information
        currentPorts = data.ports || [];

        // Refresh the All Ports modal if it is currently open
        const allPortsModal = document.getElementById("all-ports-modal");

        if (allPortsModal && allPortsModal.classList.contains("active")) {
            displayAllPorts();
        }


        // Update dashboard statistics
        document.getElementById("total-vehicles").textContent =
            data.totalVehicles;

        document.getElementById("available-ports").textContent =
            data.availablePorts;

        document.getElementById("active-sessions").textContent =
            data.activeSessions;

        document.getElementById("waiting-vehicles").textContent =
            data.waitingVehicles;

        displayChargingPorts(data.ports || []);
        displayWaitingQueue(data.waitingQueue || []);
        displayActivities(data.activities || []);

        // Hide loading screen after dashboard data is loaded
        const loadingScreen = document.getElementById("loading-screen");

        if (loadingScreen) {
            loadingScreen.classList.add("hidden");
        }

    } catch (error) {

        console.error("Dashboard error:", error);

        const loadingTitle = document.getElementById("loading-title");
        const loadingMessage = document.getElementById("loading-message");

        if (loadingTitle && loadingMessage) {
            loadingTitle.textContent = "Connecting to Server...";
            loadingMessage.textContent =
                "The server is taking longer than expected. Please wait while we try again.";
        }

    } finally {

        isDashboardLoading = false;

    }

}


// Display charging ports
function displayChargingPorts(ports) {

    const container = document.getElementById("port-grid");

    if (!container) return;

    container.innerHTML = "";

    ports.forEach(port => {

        const isCharging = port.portStatus === "Charging";

        const card = document.createElement("div");

        card.className = "port-card";

        card.innerHTML = `
            <div class="port-heading">

                <span class="port-number">
                    PORT ${String(port.portId).padStart(2, "0")}
                </span>

                <span class="status ${isCharging ? "charging" : "available"}">
                    ${port.portStatus}
                </span>

            </div>

            ${
            isCharging
                ? `
                        <div class="port-vehicle">
                            <strong>${port.vehicleId || "Unknown Vehicle"}</strong>
                            <span>${port.chargingType || "Standard"} Charging</span>
                        </div>

                        <div class="progress-info">
                            <span>Charging Progress</span>
                            <strong>${port.chargingProgress}%</strong>
                        </div>

                        <div class="progress-bar">
                            <div class="progress-fill"
                                style="width: ${port.chargingProgress}%">
                            </div>
                        </div>
                    `
                : `
                        <div class="available-content">

                            <div class="available-icon">
                                <i data-lucide="plug"></i>
                            </div>

                            <strong>Ready for Charging</strong>

                            <span>${port.chargingType || "Standard"} Port</span>

                        </div>
                    `
        }
        `;

        container.appendChild(card);

    });

    if (window.lucide) {
        lucide.createIcons();
    }

}

// Escape HTML to prevent unsafe content
function escapeHTML(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}


// Format date and time for port history
function formatHistoryDate(value) {

    if (!value) {
        return "—";
    }

    const date = new Date(
        value.replace(" ", "T") + "+08:00"
    );

    if (isNaN(date.getTime())) {
        return "—";
    }

    return date.toLocaleString("en-MY", {
        timeZone: "Asia/Kuala_Lumpur",
        day: "numeric",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit"
    });
}


// Display all charging ports in the modal
function displayAllPorts() {

    const grid = document.getElementById("all-ports-grid");

    if (!grid) return;

    // Update port summary
    const availableCount = currentPorts.filter(
        port => port.portStatus === "Available"
    ).length;

    const chargingCount = currentPorts.filter(
        port => port.portStatus === "Charging"
    ).length;

    const unavailableCount = currentPorts.filter(
        port => port.portStatus !== "Available" &&
            port.portStatus !== "Charging"
    ).length;

    document.getElementById("modal-available-count").textContent =
        availableCount;

    document.getElementById("modal-charging-count").textContent =
        chargingCount;

    document.getElementById("modal-unavailable-count").textContent =
        unavailableCount;


    // Apply selected filter
    const filteredPorts = currentPortFilter === "All"
        ? currentPorts
        : currentPorts.filter(port =>
            port.portStatus === currentPortFilter
        );

    grid.innerHTML = "";


    if (filteredPorts.length === 0) {

        grid.innerHTML = `
            <p class="history-empty">
                No ports found for this filter.
            </p>
        `;

        return;
    }


    filteredPorts.forEach(port => {

        const portId = port.portId;
        const status = port.portStatus || "Unavailable";
        const isCharging = status === "Charging";

        const progress = Math.min(
            100,
            Math.max(0, Number(port.chargingProgress) || 0)
        );

        const history = port.history || [];

        const historyIsOpen =
            expandedPortHistories.has(portId);


        const historyHTML = history.length > 0
            ? history.map(item => `

                <div class="history-item">

                    <div class="history-item-top">

                        <strong>
                            ${escapeHTML(item.vehicleId)}
                        </strong>

                        <span class="status ${
                item.sessionStatus === "Completed"
                    ? "available"
                    : item.sessionStatus === "Charging"
                        ? "charging"
                        : "unavailable"
            }">
                            ${escapeHTML(item.sessionStatus)}
                        </span>

                    </div>

                    <p>
                        Started: ${formatHistoryDate(item.startTime)}
                    </p>

                    <p>
                        Ended: ${formatHistoryDate(item.endTime)}
                    </p>

                </div>

            `).join("")
            : `
                <div class="history-empty">
                    No previous charging sessions.
                </div>
            `;


        const card = document.createElement("div");

        card.className = "all-port-card";

        card.innerHTML = `

            <div class="all-port-heading">

                <h3>
                    PORT ${String(portId).padStart(2, "0")}
                </h3>

                <span class="status ${
            isCharging
                ? "charging"
                : status === "Available"
                    ? "available"
                    : "unavailable"
        }">
                    ${escapeHTML(status)}
                </span>

            </div>


            <div class="all-port-info">

                <div>
                    <span>Charging Type</span>
                    <strong>
                        ${escapeHTML(port.chargingType || "Standard")}
                    </strong>
                </div>

                <div>
                    <span>Assigned Vehicle</span>
                    <strong>
                        ${escapeHTML(port.vehicleId || "—")}
                    </strong>
                </div>

                <div>
                    <span>Total Assignments</span>
                    <strong>
                        ${Number(port.totalAssignments) || 0}
                    </strong>
                </div>

                <div>
                    <span>Unique Vehicles</span>
                    <strong>
                        ${Number(port.uniqueVehicles) || 0}
                    </strong>
                </div>

            </div>


            <div class="all-port-progress">

                <div class="progress-info">

                    <span>Charging Progress</span>

                    <strong>
                        ${isCharging ? progress + "%" : "—"}
                    </strong>

                </div>

                <div class="progress-bar">

                    <div class="progress-fill"
                        style="width: ${isCharging ? progress : 0}%">
                    </div>

                </div>

            </div>


            <div class="all-port-actions">

                <button
                    class="history-button"
                    data-port-id="${portId}">

                    <i data-lucide="history"></i>

                    ${historyIsOpen ? "Hide History" : "View History"}

                </button>

            </div>


            <div class="port-history ${
            historyIsOpen ? "open" : ""
        }">

                <h4>Charging History</h4>

                ${historyHTML}

            </div>

        `;

        grid.appendChild(card);

    });


    if (window.lucide) {
        lucide.createIcons();
    }

}

// Display waiting queue
function displayWaitingQueue(queue) {

    const container = document.getElementById("queue-list");
    const count = document.getElementById("queue-count");

    if (!container) return;

    container.innerHTML = "";

    if (count) {
        count.textContent = `${queue.length} Vehicles`;
    }

    if (queue.length === 0) {

        container.innerHTML = "<p>No vehicles waiting.</p>";

        return;
    }

    queue.forEach(vehicle => {

        const item = document.createElement("div");

        item.className = "queue-item";

        item.innerHTML = `
            <div class="queue-position">
                ${vehicle.queuePosition}
            </div>

            <div class="queue-details">

                <strong>${vehicle.vehicleId}</strong>

                <span>
                    ${vehicle.vehicleType || "Electric Vehicle"}
                </span>

                <span>
                    ${vehicle.chargingType || "Standard"} Charging
                </span>

            </div>

            <div class="queue-waiting">
                Waiting
            </div>
        `;

        container.appendChild(item);

    });

}


// Display station activities

let showAllActivities = false;
let allActivities = [];
let activityFilter = "all";

// Display station activities
function displayActivities(activities) {

    const container = document.getElementById("activity-list");
    const viewAllButton = document.getElementById("view-all-activities");

    if (!container) return;

    allActivities = activities;

    container.innerHTML = "";

    if (viewAllButton) {
        viewAllButton.style.display = "inline-block";
    }

    // Filter activities based on selected status
    const filteredActivities = activityFilter === "all"
        ? allActivities
        : allActivities.filter(activity =>
            activity.activityType === activityFilter
        );

    if (filteredActivities.length === 0) {

        container.innerHTML = "<p>No activities found for this status.</p>";

        if (viewAllButton) {
            viewAllButton.style.display = "none";
        }

        return;
    }

    // Display first 10 or all filtered activities
    const displayedActivities = showAllActivities
        ? filteredActivities
        : filteredActivities.slice(0, 10);

    displayedActivities.forEach(activity => {

        const item = document.createElement("div");

        item.className = "activity-item";

        let icon = "activity";
        let statusClass = "info";

        if (activity.activityType === "CHARGING_STARTED") {
            icon = "battery-charging";
            statusClass = "started";

        } else if (activity.activityType === "QUEUE_JOINED") {
            icon = "clock";
            statusClass = "waiting";

        } else if (activity.activityType === "COMPLETED") {
            icon = "check-circle";
            statusClass = "completed";
        }

        const activityTime = new Date(
            activity.createdAt.replace(" ", "T") + "+08:00"
        );

        const dateText = activityTime.toLocaleDateString("en-MY", {
            day: "2-digit",
            month: "short",
            year: "numeric",
            timeZone: "Asia/Kuala_Lumpur"
        });

        const timeText = activityTime.toLocaleTimeString("en-MY", {
            hour: "2-digit",
            minute: "2-digit",
            hour12: true,
            timeZone: "Asia/Kuala_Lumpur"
        });

        item.innerHTML = `
            <div class="activity-icon ${statusClass}">
                <i data-lucide="${icon}"></i>
            </div>

            <div class="activity-details">
                <strong>${activity.description}</strong>
                <p>${activity.vehicleId}</p>
            </div>

            <span class="activity-time">${dateText} · ${timeText}</span>
        `;

        container.appendChild(item);

    });

    // Update View All button
    if (viewAllButton) {

        if (filteredActivities.length <= 10) {
            viewAllButton.style.display = "none";

        } else {
            viewAllButton.style.display = "inline-block";

            viewAllButton.textContent = showAllActivities
                ? "Show Less"
                : "View All";
        }
    }

    if (window.lucide) {
        lucide.createIcons();
    }
}

// Filter dropdown
document.getElementById("activity-filter").addEventListener(
    "change",
    function() {

        activityFilter = this.value;

        showAllActivities = false;

        displayActivities(allActivities);

    }
);

// View All activities button
document.getElementById("view-all-activities").addEventListener(
    "click",
    function() {

        showAllActivities = !showAllActivities;

        displayActivities(allActivities);

    }
);



// Submit new charging request
document.getElementById("request-form").addEventListener(
    "submit",
    async function(event) {

        event.preventDefault();

        const vehicleId = document
            .getElementById("vehicle-id")
            .value.trim();

        const chargingType = document
            .getElementById("charging-type")
            .value;

        const submitButton = this.querySelector(
            'button[type="submit"]'
        );

        if (submitButton) {

            submitButton.disabled = true;

            submitButton.textContent = "Submitting...";

        }

        try {

            const response = await fetch(
                `${API_BASE_URL}/api/requests`,
                {
                    method: "POST",

                    headers: {
                        "Content-Type": "application/json"
                    },

                    body: JSON.stringify({
                        vehicleId: vehicleId,
                        chargingType: chargingType
                    })
                }
            );

            const result = await response.json();

            if (!response.ok) {

                alert(result.error || "Unable to submit request.");

                return;
            }

            alert(result.message);

            document.getElementById("request-form").reset();

            await loadDashboardData();

        } catch (error) {

            console.error("Request error:", error);

            alert("Unable to connect to the charging server.");

        } finally {

            if (submitButton) {

                submitButton.disabled = false;

                submitButton.innerHTML =
                    '<i data-lucide="plus"></i> Submit Request';

                if (window.lucide) {
                    lucide.createIcons();
                }

            }

        }

    }
);

// =================================
// ALL PORTS MODAL EVENT LISTENERS
// =================================

const allPortsButton = document.getElementById("all-ports-button");
const allPortsModal = document.getElementById("all-ports-modal");
const closeAllPortsButton = document.getElementById("close-all-ports");

// Reset and close All Ports modal
function closeAllPortsModal() {

    allPortsModal.classList.remove("active");
    document.body.classList.remove("modal-open");

    // Reset expanded histories
    expandedPortHistories.clear();

    // Reset filter to All Ports
    currentPortFilter = "All";

    document.querySelectorAll(".port-filter").forEach(button => {
        button.classList.toggle(
            "active",
            button.dataset.filter === "All"
        );
    });

    displayAllPorts();
}


// Open All Ports modal
if (allPortsButton && allPortsModal) {

    allPortsButton.addEventListener("click", function() {

        allPortsModal.classList.add("active");
        document.body.classList.add("modal-open");

        // Return popup to the top
        allPortsModal.scrollTop = 0;

        const modalContainer =
            allPortsModal.querySelector(".modal-container");

        if (modalContainer) {
            modalContainer.scrollTop = 0;
        }

        displayAllPorts();

    });

}


// Close using X button
if (closeAllPortsButton && allPortsModal) {

    closeAllPortsButton.addEventListener("click", closeAllPortsModal);

}

// Close when clicking outside
if (allPortsModal) {

    allPortsModal.addEventListener("click", function(event) {

        if (event.target === allPortsModal) {
            closeAllPortsModal();
        }

    });

}

// Close using Escape key
document.addEventListener("keydown", function(event) {

    if (
        event.key === "Escape" &&
        allPortsModal &&
        allPortsModal.classList.contains("active")
    ) {
        closeAllPortsModal();
    }

});


// =================================
// PORT FILTER BUTTONS
// =================================

document.querySelectorAll(".port-filter").forEach(button => {

    button.addEventListener("click", function() {

        currentPortFilter = this.dataset.filter;

        // Update active filter button
        document.querySelectorAll(".port-filter").forEach(filter => {
            filter.classList.remove("active");
        });

        this.classList.add("active");

        displayAllPorts();

    });

});


// =================================
// VIEW PORT HISTORY
// =================================

const allPortsGrid = document.getElementById("all-ports-grid");

if (allPortsGrid) {

    allPortsGrid.addEventListener("click", function(event) {

        const historyButton = event.target.closest(".history-button");

        if (!historyButton) return;

        const portId = Number(historyButton.dataset.portId);

        if (expandedPortHistories.has(portId)) {

            expandedPortHistories.delete(portId);

        } else {

            expandedPortHistories.add(portId);

        }

        displayAllPorts();

    });

}

// Initial dashboard loading
loadDashboardData();


// Refresh dashboard every 3 seconds
setInterval(loadDashboardData, 3000);


// Initialize Lucide icons
if (window.lucide) {
    lucide.createIcons();
}


// SIDEBAR NAVIGATION

const menuLinks = document.querySelectorAll(".menu-link");

const navigationSections = [
    document.getElementById("dashboard"),
    document.getElementById("charging-ports"),
    document.getElementById("waiting-queue"),
    document.getElementById("activities")
];

// Highlight the selected sidebar menu
function updateActiveMenu() {

    const scrollPosition = window.scrollY + 180;

    let currentSection = "dashboard";

    navigationSections.forEach(section => {

        if (section && section.offsetTop <= scrollPosition) {
            currentSection = section.id;
        }

    });

    menuLinks.forEach(link => {

        link.classList.remove("active");

        if (link.getAttribute("href") === `#${currentSection}`) {
            link.classList.add("active");
        }

    });

}

// Update menu when user scrolls
window.addEventListener("scroll", updateActiveMenu);

// Update menu when user clicks a navigation link
menuLinks.forEach(link => {

    link.addEventListener("click", function() {

        menuLinks.forEach(item => {
            item.classList.remove("active");
        });

        this.classList.add("active");

    });

});

// Set the correct active menu when page loads
updateActiveMenu();

